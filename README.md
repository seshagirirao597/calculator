# Calculator

A responsive calculator with keyboard support, light/dark themes, and a minimal EKS-ready container.

## Run locally

Open `index.html` directly, or serve the directory:

```powershell
python -m http.server 8080
```

Then open `http://localhost:8080`.

## Deploy to EKS

Prerequisites:

- authenticated AWS CLI
- Docker
- kubectl
- an existing EKS cluster
- permission to create/use an ECR repository

Run:

```powershell
.\deploy.ps1 -Region us-east-1 -ClusterName my-cluster -RepositoryName calculator
```

The script builds and pushes the image to ECR, applies the Kubernetes deployment and LoadBalancer service, and waits for rollout completion.

## GitHub Actions CI/CD

The workflow in `.github/workflows/deploy.yml` builds and pushes the image to ECR, connects to EKS using GitHub OIDC, and deploys `helm/calculator` with Helm.

Configure these GitHub repository or environment variables:

| Variable | Example |
| --- | --- |
| `AWS_REGION` | `us-east-1` |
| `AWS_ROLE_ARN` | `arn:aws:iam::123456789012:role/github-actions-calculator` |
| `EKS_CLUSTER_NAME` | `calculator-cluster` |
| `ECR_REPOSITORY` | `calculator` |
| `HELM_RELEASE` | `calculator` |
| `HELM_NAMESPACE` | `calculator` |
| `GITHUB_ENVIRONMENT` | `production` |
| `HELM_CHART_PATH` | `helm/calculator` (optional) |

The IAM role must trust GitHub Actions through OIDC and allow ECR push, EKS access, and Kubernetes deployment permissions. Create the ECR repository before the first workflow run or grant the role permission to create it.

Push to `main` or run **Build and deploy calculator** manually from the Actions tab.
