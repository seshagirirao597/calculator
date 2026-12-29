param(
    [Parameter(Mandatory = $true)][string]$Region,
    [Parameter(Mandatory = $true)][string]$ClusterName,
    [Parameter(Mandatory = $true)][string]$RepositoryName
)

$ErrorActionPreference = "Stop"

$accountId = (aws sts get-caller-identity --query Account --output text)
$ecrUri = "$accountId.dkr.ecr.$Region.amazonaws.com/$RepositoryName"

aws ecr describe-repositories --repository-names $RepositoryName --region $Region *> $null
if ($LASTEXITCODE -ne 0) {
    aws ecr create-repository --repository-name $RepositoryName --region $Region | Out-Null
}

aws ecr get-login-password --region $Region | docker login --username AWS --password-stdin "$accountId.dkr.ecr.$Region.amazonaws.com"
docker build -t calculator:latest .
docker tag calculator:latest "${ecrUri}:latest"
docker push "${ecrUri}:latest"

aws eks update-kubeconfig --region $Region --name $ClusterName
(Get-Content k8s/deployment.yaml) -replace "REPLACE_WITH_ECR_IMAGE", "${ecrUri}:latest" | Set-Content k8s/deployment.rendered.yaml
kubectl apply -f k8s/deployment.rendered.yaml
kubectl apply -f k8s/service.yaml
kubectl rollout status deployment/calculator
kubectl get service calculator
