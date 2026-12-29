# Java Weather Application

A dependency-free Java 25 weather application with a responsive UI. It uses Open-Meteo for geocoding and weather forecasts, so no API key is required.

## Run

```powershell
cd weather-app
javac -d out src/WeatherApp.java
java -cp out WeatherApp
```

Open `http://localhost:8080`.

The application uses `PORT` from the environment when provided.

## GitHub Actions deployment to EKS

The workflow `.github/workflows/deploy-weather.yml` builds the container, pushes it to ECR, and deploys `weather-app/helm/weather-app` using GitHub OIDC.

Configure these GitHub repository or environment variables:

| Variable | Purpose |
| --- | --- |
| `AWS_REGION` | AWS region containing EKS and ECR |
| `AWS_ROLE_ARN` | IAM role ARN trusted by GitHub Actions OIDC |
| `EKS_CLUSTER_NAME` | Existing EKS cluster name |
| `WEATHER_ECR_REPOSITORY` | ECR repository name |
| `WEATHER_HELM_RELEASE` | Helm release name |
| `WEATHER_HELM_NAMESPACE` | Kubernetes namespace |

The IAM role needs ECR push/read permissions and EKS/Kubernetes permissions. The ECR repository must exist before the first run.
