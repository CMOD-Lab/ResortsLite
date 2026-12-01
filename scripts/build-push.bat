@echo off & setlocal enabledelayedexpansion

set "PROJECT_NAME=withblocker"
set "IMAGE_NAME=%PROJECT_NAME%"

echo === Build and push - %IMAGE_NAME% ===
echo Select the registry
echo   1. AWS ECR (target platform)
echo   2. Docker Hub
set /p REGISTRY_CHOICE="Enter choice (1 or 2): "

if "!REGISTRY_CHOICE!"=="1" (
    set /p AWS_REGION="Enter AWS region (for example us-east-1): "
    set /p AWS_ACCOUNT_ID="Enter AWS account ID: "
    set /p ECR_REPO="Enter ECR repository name (Enter for !IMAGE_NAME!): "
    if "!ECR_REPO!"=="" set "ECR_REPO=!IMAGE_NAME!"
) else if "!REGISTRY_CHOICE!"=="2" (
    set /p DOCKER_USERNAME="Enter Docker Hub username: "
    set /p DOCKER_PASSWORD="Enter Docker Hub password or access token: "
    set /p DOCKER_REPO="Enter Docker Hub repository name (Enter for !IMAGE_NAME!): "
    if "!DOCKER_REPO!"=="" set "DOCKER_REPO=!IMAGE_NAME!"
) else (
    echo Invalid choice, enter 1 or 2
    exit /b 1
)

set /p IMAGE_TAG="Enter IMAGE_TAG (Enter for latest): "
if "!IMAGE_TAG!"=="" set "IMAGE_TAG=latest"
powershell -NoProfile -Command "('!IMAGE_TAG!'.ToLower() -replace '[^a-z0-9._-]+','-').Trim('-')" > "%TEMP%\withblocker-tag.txt"
set /p IMAGE_TAG=<"%TEMP%\withblocker-tag.txt"
del "%TEMP%\withblocker-tag.txt" >nul 2>&1
if "!IMAGE_TAG!"=="" set "IMAGE_TAG=latest"

rem the colon character is taken from SystemRoot (C drive) to keep colons out of assignments
set "COLON=!SystemRoot:~1,1!"
if "!REGISTRY_CHOICE!"=="1" (
    set "REGISTRY_URL=!AWS_ACCOUNT_ID!.dkr.ecr.!AWS_REGION!.amazonaws.com"
    set "FULL_IMAGE_NAME=!REGISTRY_URL!/!ECR_REPO!!COLON!!IMAGE_TAG!"
) else (
    set "FULL_IMAGE_NAME=!DOCKER_USERNAME!/!DOCKER_REPO!!COLON!!IMAGE_TAG!"
)

echo Building image !FULL_IMAGE_NAME!
docker build -f Dockerfile -t !FULL_IMAGE_NAME! .
if !ERRORLEVEL! neq 0 (echo Docker build failed & exit /b 1)

if "!REGISTRY_CHOICE!"=="1" (
    echo Logging in to AWS ECR
    aws ecr get-login-password --region !AWS_REGION! | docker login --username AWS --password-stdin !REGISTRY_URL!
    if !ERRORLEVEL! neq 0 (echo ECR login failed & exit /b 1)
    aws ecr describe-repositories --repository-names !ECR_REPO! --region !AWS_REGION! >nul 2>&1
    if !ERRORLEVEL! neq 0 (echo Creating ECR repository... & aws ecr create-repository --repository-name !ECR_REPO! --region !AWS_REGION!)
) else (
    echo Logging in to Docker Hub
    echo !DOCKER_PASSWORD! | docker login --username !DOCKER_USERNAME! --password-stdin
    if !ERRORLEVEL! neq 0 (echo Docker Hub login failed & exit /b 1)
)

echo Pushing !FULL_IMAGE_NAME!
docker push !FULL_IMAGE_NAME!
if !ERRORLEVEL! neq 0 (echo Docker push failed & exit /b 1)

echo Done. Pushed image !FULL_IMAGE_NAME!
echo Use this image URI when running scripts\deploy-image.bat
endlocal
