@echo off & setlocal enabledelayedexpansion

set "APP_NAME=withblocker"
set "NAMESPACE=withblocker"
rem the colon character is taken from SystemRoot (C drive) to keep colons out of echo lines
set "COLON=!SystemRoot:~1,1!"

where aws >nul 2>&1
if !ERRORLEVEL! neq 0 (echo The AWS CLI is required & exit /b 1)
where kubectl >nul 2>&1
if !ERRORLEVEL! neq 0 (echo kubectl is required & exit /b 1)

echo === Deploy !APP_NAME! to AWS EKS ===
set /p AWS_REGION="Enter AWS region (for example us-east-1): "
set /p CLUSTER_NAME="Enter EKS cluster name: "
set /p IMAGE_URI="Enter the image URI (registry/repository and tag): "

if "!AWS_REGION!"=="" (echo Region is required & exit /b 1)
if "!CLUSTER_NAME!"=="" (echo Cluster name is required & exit /b 1)
if "!IMAGE_URI!"=="" (echo Image URI is required & exit /b 1)

set "REDIS_HOST="
set "REDIS_PORT="
set "REDIS_SSL="
set "PAYMENT_API_URL="
set "REDIS_PASSWORD="
set /p REDIS_HOST="Enter value for REDIS_HOST (or press Enter to skip): "
set /p REDIS_PORT="Enter value for REDIS_PORT (or press Enter to skip): "
set /p REDIS_SSL="Enter value for REDIS_SSL (or press Enter to skip): "
set /p PAYMENT_API_URL="Enter value for PAYMENT_API_URL (or press Enter to skip): "
if "!REDIS_PORT!"=="" set "REDIS_PORT=6379"
if "!REDIS_SSL!"=="" set "REDIS_SSL=false"
if "!PAYMENT_API_URL!"=="" set "PAYMENT_API_URL=http!COLON!//payment-service!COLON!9090/payments/charge"

rem the credential is read without echo through PowerShell
powershell -NoProfile -Command "$p = Read-Host 'Enter value for REDIS_PASSWORD (credential, hidden)' -AsSecureString; [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($p))" > "%TEMP%\withblocker-pw.txt"
set /p REDIS_PASSWORD=<"%TEMP%\withblocker-pw.txt"
del "%TEMP%\withblocker-pw.txt" >nul 2>&1

echo Configuring kubectl for cluster !CLUSTER_NAME!
aws eks update-kubeconfig --region !AWS_REGION! --name !CLUSTER_NAME!
if !ERRORLEVEL! neq 0 (echo aws eks update-kubeconfig failed & exit /b 1)
kubectl cluster-info
if !ERRORLEVEL! neq 0 (echo kubectl cannot reach the cluster & exit /b 1)

echo Applying the namespace
kubectl apply -f kubernetes\namespace.yaml
if !ERRORLEVEL! neq 0 (echo Namespace apply failed & exit /b 1)

echo Creating the Secret !APP_NAME!-secrets
kubectl create secret generic !APP_NAME!-secrets -n !NAMESPACE! --from-literal=REDIS_PASSWORD="!REDIS_PASSWORD!" --dry-run=client -o yaml | kubectl apply -f -
if !ERRORLEVEL! neq 0 (echo Secret creation failed & exit /b 1)

echo Filling in the placeholders - the template is restored afterwards
copy /y kubernetes\deployment.yaml "%TEMP%\withblocker-deployment.yaml.orig" >nul
powershell -NoProfile -Command "(Get-Content kubernetes\deployment.yaml -Raw).Replace('{{IMAGE_URI}}','!IMAGE_URI!').Replace('{{NAMESPACE}}','!NAMESPACE!').Replace('{{REDIS_HOST}}','!REDIS_HOST!').Replace('{{REDIS_PORT}}','!REDIS_PORT!').Replace('{{REDIS_SSL}}','!REDIS_SSL!').Replace('{{PAYMENT_API_URL}}','!PAYMENT_API_URL!') | Set-Content kubernetes\deployment.yaml"
if !ERRORLEVEL! neq 0 (echo Placeholder replacement failed & copy /y "%TEMP%\withblocker-deployment.yaml.orig" kubernetes\deployment.yaml >nul & exit /b 1)

kubectl apply -f kubernetes\deployment.yaml
set "DEPLOY_RESULT=!ERRORLEVEL!"
copy /y "%TEMP%\withblocker-deployment.yaml.orig" kubernetes\deployment.yaml >nul
del "%TEMP%\withblocker-deployment.yaml.orig" >nul 2>&1
if !DEPLOY_RESULT! neq 0 (echo Deployment apply failed & exit /b 1)

kubectl apply -f kubernetes\service.yaml
if !ERRORLEVEL! neq 0 (echo Service apply failed & exit /b 1)
kubectl apply -f kubernetes\ingress.yaml
if !ERRORLEVEL! neq 0 (echo Ingress apply failed & exit /b 1)

echo Waiting for the rollout
kubectl rollout status deployment/!APP_NAME! -n !NAMESPACE! --timeout=300s
if !ERRORLEVEL! neq 0 (
    echo The rollout failed. Roll back with kubectl rollout undo deployment/!APP_NAME! -n !NAMESPACE!
    echo Inspect with kubectl describe pods -n !NAMESPACE! and kubectl logs deployment/!APP_NAME! -n !NAMESPACE!
    exit /b 1
)

kubectl get pods,svc,ingress -n !NAMESPACE!

set "INGRESS_HOST="
kubectl get ingress !APP_NAME!-ingress -n !NAMESPACE! -o jsonpath="{.status.loadBalancer.ingress[0].hostname}" > "%TEMP%\withblocker-ingress.txt" 2>nul
set /p INGRESS_HOST=<"%TEMP%\withblocker-ingress.txt"
del "%TEMP%\withblocker-ingress.txt" >nul 2>&1
if "!INGRESS_HOST!"=="" (
    echo The ALB address is not ready yet. Check with kubectl get ingress -n !NAMESPACE!
) else (
    echo Application URL is http!COLON!//!INGRESS_HOST!/
)
echo Rollback if needed - kubectl rollout undo deployment/!APP_NAME! -n !NAMESPACE!
endlocal
