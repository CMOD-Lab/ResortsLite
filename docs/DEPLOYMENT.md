# WithBlocker – Deployment Guide (Docker and AWS EKS)

WithBlocker (ResortsLite) is a Spring Boot 2.7.x / Java 8 REST application (Maven, runnable jar, port 8080). This guide covers local runs with Docker Compose, building and pushing the image to AWS ECR, and deploying it to AWS EKS with kubectl.

## 1. Prerequisites and system requirements

- Docker 20.10+ (local builds and Compose).
- AWS CLI v2, configured with `aws configure` or SSO.
- kubectl matching the cluster's Kubernetes version.
- eksctl (to create a cluster, optional if you already have one).
- IAM permissions: `ecr:*` on the repository (GetAuthorizationToken, CreateRepository, DescribeRepositories, BatchCheckLayerAvailability, PutImage, InitiateLayerUpload, UploadLayerPart, CompleteLayerUpload), `eks:DescribeCluster`, and rights mapped in the cluster (aws-auth / access entries) to create namespaces, secrets, deployments, services and ingresses.
- A Redis instance (Amazon ElastiCache for Redis) reachable from the cluster: the application stores HTTP sessions and the booking cache there. Redis is not part of this repository's container files.
- AWS Load Balancer Controller installed in the cluster (for the ALB ingress).
- Resources: 2 replicas, each requesting 250m CPU / 512Mi and limited to 500m CPU / 1Gi.

The application's own work does not end after start-up: it is a long-running web server.

## 2. Local setup with Docker Compose

`docker-compose.yml` runs only the application. Redis is external: export its details first.

```bash
export REDIS_HOST=my-redis.example.com
export REDIS_PASSWORD=change-me      # never written into a file
# optional: REDIS_PORT (6379), REDIS_SSL (false), PAYMENT_API_URL, SPRING_PROFILES_ACTIVE
docker compose up --build
curl http://localhost:8080/actuator/health/readiness
```

Compose mounts the named volumes `withblocker-reports` and `withblocker-backups` on `/app/reports` and `/app/backups`.

## 3. Build and push

From the repository root:

```bash
./scripts/build-push.sh        # Linux / macOS
scripts\build-push.bat         # Windows
```

The script asks for the registry (1. AWS ECR, 2. Docker Hub), then its details (region and account id, or Docker Hub user), then `IMAGE_TAG` (empty means `latest`). It runs `docker build -f Dockerfile -t <registry>/<repo>:<tag> .`, logs in (for ECR: `aws ecr get-login-password`), creates the ECR repository if it is missing and pushes. The final line prints the full image URI to give to the deploy script.

## 4. AWS EKS cluster setup and kubectl configuration

Create a cluster (example):

```bash
eksctl create cluster --name my-cluster --region us-east-1 --nodes 2
eksctl utils associate-iam-oidc-provider --cluster my-cluster --region us-east-1 --approve
```

Install the AWS Load Balancer Controller (see the AWS documentation) so that `kubernetes.io/ingress.class: alb` ingresses create an ALB. Configure kubectl:

```bash
aws eks update-kubeconfig --region us-east-1 --name my-cluster
kubectl cluster-info
```

Allow the nodes' security group to reach the ElastiCache security group on port 6379.

## 5. Kubernetes deployment walkthrough

Run `./scripts/deploy-image.sh` (or `scripts\deploy-image.bat`). It asks for the region, cluster name, image URI, the values of REDIS_HOST, REDIS_PORT, REDIS_SSL, PAYMENT_API_URL (Enter skips; defaults apply to port, SSL and payment URL) and the Redis password (hidden). It then configures kubectl, applies the manifests in this order, fills the `{{...}}` placeholders in `kubernetes/deployment.yaml` (restoring the template afterwards), waits for the rollout and prints the pods, service, ingress and the application URL.

| Manifest | Content |
|---|---|
| `kubernetes/namespace.yaml` | Namespace `withblocker`, label `name: withblocker`. |
| (script) Secret `withblocker-secrets` | Key `REDIS_PASSWORD`, created with `kubectl create secret generic ... --dry-run=client -o yaml \| kubectl apply -f -` before the deployment. |
| `kubernetes/deployment.yaml` | Deployment `withblocker`, 2 replicas, image `{{IMAGE_URI}}`, port 8080, env (SERVER_PORT, REDIS_*, PAYMENT_API_URL, REPORT_PATH, BACKUP_PATH), the password from the Secret, resources, liveness `/actuator/health/liveness` and readiness `/actuator/health/readiness` probes, emptyDir volumes on `/app/reports` and `/app/backups`. |
| `kubernetes/service.yaml` | Service `withblocker-service`, ClusterIP, port 80 to 8080. |
| `kubernetes/ingress.yaml` | Ingress `withblocker-ingress` with ALB annotations (`internet-facing`), host `withblocker.example.com`, path `/` to the service. |

Change the ingress host to your own domain before production use. Sessions are in Redis, so no session affinity is needed on the Service or ALB.

## 6. Configuration management and environment variables

| Variable | Purpose | Default |
|---|---|---|
| `SERVER_PORT` | HTTP port (also read by the code) | 8080 |
| `SPRING_PROFILES_ACTIVE` | Spring profile | default |
| `REDIS_HOST`, `REDIS_PORT` | Redis for sessions and cache | localhost, 6379 |
| `REDIS_SSL` | TLS to ElastiCache (in-transit encryption) | false |
| `REDIS_PASSWORD` | Redis auth token (credential, Kubernetes Secret) | empty |
| `CACHE_TTL_MS` | Booking cache time to live | 600000 |
| `PAYMENT_API_URL` | Payment service endpoint | http://payment-service:9090/payments/charge |
| `REPORT_PATH`, `BACKUP_PATH` | Report and backup directories | /app/reports, /app/backups |
| `JAVA_OPTS` | JVM options | see Java notes |

## 7. Security considerations and best practices

- Credentials only in the Kubernetes Secret (or AWS Secrets Manager with the External Secrets Operator); never in ConfigMaps, manifests or images.
- The container runs as a non-root user; the base image is `amazoncorretto:8`.
- Enable ElastiCache in-transit encryption and set `REDIS_SSL=true`; restrict security groups.
- Known issues in the code base outside this containerization job, to address later: the hard-coded database values and SQL built by string concatenation in `BookingService`, MD5 hashing, the vulnerable log4j-core 2.14.1 and commons-collections 3.2.1 dependencies, and the enabled H2 console.
- The application's database is an in-memory H2 (`jdbc:h2:mem`), so bookings are lost on restart and are not shared between replicas.
- Use ECR image scanning and restrict who can push.

## 8. Java notes

- JVM: `JAVA_OPTS=-Xmx512m -Xms256m -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0`. The pod limit is 1Gi; `-Xmx512m` keeps the heap well below it (Metaspace, threads and buffers need the rest). If you raise the memory limit, raise `-Xmx` (or remove it and rely on MaxRAMPercentage) accordingly. `TZ=UTC`, `LANG=C.UTF-8`.
- The entrypoint is `sh -c "exec java $JAVA_OPTS -jar /app/app.jar"`, so java receives SIGTERM for a graceful shutdown.
- Spring profiles: set `SPRING_PROFILES_ACTIVE` (the project has no profile-specific files today).
- Health: the application has Spring Boot Actuator (`spring-boot-starter-actuator`), exposing `health` only, with probes enabled: `/actuator/health/liveness` and `/actuator/health/readiness` on port 8080 are used by the Kubernetes probes and the ALB health check; `/actuator/health` is the aggregate (it includes Redis and the database, so it reports DOWN when Redis is unreachable).
- Start-up takes about 20-40 seconds, hence the probe initial delays (45s liveness, 30s readiness).

## 9. Troubleshooting

- Pod failures: `kubectl get pods -n withblocker`, `kubectl describe pod <pod> -n withblocker`, `kubectl logs <pod> -n withblocker`. `ImagePullBackOff`: check the image URI and that the node role can pull from ECR. `CrashLoopBackOff` or OOMKilled: check logs and memory settings. Session or cache errors such as "Unable to connect to Redis": check REDIS_HOST, REDIS_PORT, REDIS_SSL, REDIS_PASSWORD and the security groups.
- Service issues: `kubectl get endpoints -n withblocker`; empty endpoints mean the readiness probe fails or the selector `app: withblocker` does not match. Test with `kubectl port-forward svc/withblocker-service 8080:80 -n withblocker`.
- Ingress problems: `kubectl describe ingress withblocker-ingress -n withblocker`; check that the AWS Load Balancer Controller runs in `kube-system`, the subnets are tagged for ELB, and that the ALB target health is healthy. The ALB address appears under `status.loadBalancer`; point DNS for your host to it.

## 10. Scaling and management

- Scale: `kubectl scale deployment/withblocker -n withblocker --replicas=4`.
- HPA (needs metrics-server): `kubectl autoscale deployment withblocker -n withblocker --cpu-percent=70 --min=2 --max=10`.
- Rolling update: deploy a new image with `kubectl set image deployment/withblocker withblocker=<new image URI> -n withblocker`, then `kubectl rollout status deployment/withblocker -n withblocker`.
- Rollback: `kubectl rollout undo deployment/withblocker -n withblocker`; history with `kubectl rollout history deployment/withblocker -n withblocker`.
- Not run here: the images, the manifests on a cluster and the scripts were not executed in this environment (no Docker, AWS or cluster).
