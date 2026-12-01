#!/bin/bash
# Deploys the pushed withblocker image to AWS EKS with kubectl.
set -e
set -o pipefail

APP_NAME="withblocker"
NAMESPACE="withblocker"

command -v aws >/dev/null 2>&1 || { echo "ERROR: the AWS CLI is required"; exit 1; }
command -v kubectl >/dev/null 2>&1 || { echo "ERROR: kubectl is required"; exit 1; }

echo "=== Deploy $APP_NAME to AWS EKS ==="
read -r -p "Enter AWS region (for example us-east-1): " AWS_REGION
read -r -p "Enter EKS cluster name: " CLUSTER_NAME
read -r -p "Enter the image URI (registry/repository:tag): " IMAGE_URI

if [ -z "$AWS_REGION" ] || [ -z "$CLUSTER_NAME" ] || [ -z "$IMAGE_URI" ]; then
  echo "ERROR: region, cluster name and image URI are required"
  exit 1
fi

read -r -p "Enter value for REDIS_HOST (or press Enter to skip): " REDIS_HOST
read -r -p "Enter value for REDIS_PORT (or press Enter to skip): " REDIS_PORT
read -r -p "Enter value for REDIS_SSL (or press Enter to skip): " REDIS_SSL
read -r -p "Enter value for PAYMENT_API_URL (or press Enter to skip): " PAYMENT_API_URL
REDIS_PORT=${REDIS_PORT:-6379}
REDIS_SSL=${REDIS_SSL:-false}
PAYMENT_API_URL=${PAYMENT_API_URL:-http://payment-service:9090/payments/charge}
read -r -s -p "Enter value for REDIS_PASSWORD (credential, input hidden; press Enter for none): " REDIS_PASSWORD
echo

echo "Configuring kubectl for cluster $CLUSTER_NAME ..."
aws eks update-kubeconfig --region "$AWS_REGION" --name "$CLUSTER_NAME" || { echo "ERROR: aws eks update-kubeconfig failed"; exit 1; }
kubectl cluster-info || exit 1

# Keep the manifest template intact: it is restored when the script ends
DEPLOY_BACKUP=$(mktemp)
cp kubernetes/deployment.yaml "$DEPLOY_BACKUP"
restore_manifest() {
  cp "$DEPLOY_BACKUP" kubernetes/deployment.yaml
  rm -f "$DEPLOY_BACKUP" kubernetes/deployment.yaml.bak
}
trap restore_manifest EXIT

echo "Creating namespace ..."
kubectl apply -f kubernetes/namespace.yaml || { echo "ERROR: namespace apply failed"; exit 1; }

echo "Creating the Secret ${APP_NAME}-secrets ..."
kubectl create secret generic ${APP_NAME}-secrets -n ${NAMESPACE} --from-literal=REDIS_PASSWORD="$REDIS_PASSWORD" --dry-run=client -o yaml | kubectl apply -f - || { echo "ERROR: secret creation failed"; exit 1; }

echo "Filling in the placeholders ..."
sed -i.bak 's|{{IMAGE_URI}}|'"$IMAGE_URI"'|g' kubernetes/deployment.yaml
sed -i.bak 's|{{NAMESPACE}}|'"$NAMESPACE"'|g' kubernetes/deployment.yaml
sed -i.bak 's|{{REDIS_HOST}}|'"$REDIS_HOST"'|g' kubernetes/deployment.yaml
sed -i.bak 's|{{REDIS_PORT}}|'"$REDIS_PORT"'|g' kubernetes/deployment.yaml
sed -i.bak 's|{{REDIS_SSL}}|'"$REDIS_SSL"'|g' kubernetes/deployment.yaml
sed -i.bak 's|{{PAYMENT_API_URL}}|'"$PAYMENT_API_URL"'|g' kubernetes/deployment.yaml
rm -f kubernetes/deployment.yaml.bak

echo "Applying the manifests ..."
kubectl apply -f kubernetes/deployment.yaml || { echo "ERROR: deployment apply failed"; exit 1; }
kubectl apply -f kubernetes/service.yaml || { echo "ERROR: service apply failed"; exit 1; }
kubectl apply -f kubernetes/ingress.yaml || { echo "ERROR: ingress apply failed"; exit 1; }

echo "Waiting for the rollout ..."
if ! kubectl rollout status deployment/${APP_NAME} -n ${NAMESPACE} --timeout=300s; then
  echo "ERROR: the rollout failed. Roll back with:"
  echo "  kubectl rollout undo deployment/${APP_NAME} -n ${NAMESPACE}"
  echo "  kubectl describe pods -n ${NAMESPACE}"
  echo "  kubectl logs deployment/${APP_NAME} -n ${NAMESPACE}"
  exit 1
fi

kubectl get pods,svc,ingress -n ${NAMESPACE}

INGRESS_HOST=$(kubectl get ingress ${APP_NAME}-ingress -n ${NAMESPACE} -o jsonpath='{.status.loadBalancer.ingress[0].hostname}' 2>/dev/null || true)
if [ -n "$INGRESS_HOST" ]; then
  echo "Application URL: http://$INGRESS_HOST/"
else
  echo "The ALB address is not ready yet; check with: kubectl get ingress -n ${NAMESPACE}"
fi
echo "Rollback if needed: kubectl rollout undo deployment/${APP_NAME} -n ${NAMESPACE}"
