# Trilha B — AWS EKS + ECR (alternativa à trilha kind)

**Não execute esta trilha sem aceitar custos.** Nada aqui foi provisionado nesta revisão. Use conta pessoal descartável, MFA/SSO e uma role autorizada; não use root, chaves compartilhadas, ambiente de empresa ou nomes existentes. O cluster de estudo possui **1 worker**, sem HA, NAT Gateway, load balancer público, banco persistente ou Auto Mode. Configure AWS Budgets/alarme e um lembrete para excluir **antes de criar**. Alertas têm atraso e NÃO encerram recursos automaticamente. A configuração é um modelo revisado com documentação, não foi validada por criação real.

## 1. Pré-requisitos e planejamento

AWS CLI v2 atualizado, eksctl atualizado (>= 0.215.0 para cleanup do guia), kubectl compatível com a versão do Kubernetes, Docker/Buildx, Git e Bash. Em Linux/macOS/WSL, use o profile pessoal que tenha acesso temporário às operações EKS/EC2/VPC/IAM/CloudFormation/ECR necessárias; não conceda AdministradorAccess a um agente. Para IAM Identity Center, configure profile via `aws configure sso` e autentique com `aws sso login --profile SEU_PROFILE`.

```bash
export AWS_PROFILE=SEU_PROFILE   # substitua
export AWS_REGION=us-east-1
export CLUSTER=harness-course-eks
export REPO=harness-course-eks-api
aws sts get-caller-identity
aws eks list-clusters --region "$AWS_REGION"
aws ecr describe-repositories --region "$AWS_REGION" --query 'repositories[].repositoryName'
aws eks describe-cluster-versions --region "$AWS_REGION" \
  --version-status STANDARD_SUPPORT \
  --query 'clusterVersions[].{version:clusterVersion,end:endOfStandardSupportDate}' --output table
```

Se o cluster ou repo já existir, **pare** e escolha nomes novos em todas as variáveis e no arquivo. Confirme conta/região/identidade; região de exemplo Virgínia do Norte, não São Paulo. Selecione uma versão em suporte padrão compatível com seu eksctl e agente Harness. Consulte Pricing Calculator antes da execução: controle EKS padrão ~US$ 0,10/h, t3.large Linux on-demand ~US$ 0,084/h, IPv4 público ~US$ 0,005/h, gp3 30 GB ~US$ 2,40/mês pro rata; aproximadamente US$ 1,54 em 8 horas (US$ 4,62/dia ou US$ 140/730 h), mais ECR, dados, créditos de CPU T3, logs, impostos e eventual licença. Sem garantia; não inclui o tempo além das 8h. Versão em suporte estendido custa US$ 0,60/h no total apenas pelo control plane (US$ 0,50/h a mais). NAT, se incluído, tem tarifa horária e por dados; EBS retido, ECR e logs podem continuar cobrando. Consulte preços atuais da região.

## 2. Criar cluster (AÇÃO COBRÁVEL)

```bash
test -f aws/eksctl-cluster.yaml || cp aws/eksctl-cluster.yaml.example aws/eksctl-cluster.yaml
# No editor, substitua REPLACE_STANDARD_VERSION e REPLACE_WITH_YOUR_PUBLIC_IPV4.
# Mantenha /32, use o IP público de saída do administrador, NÃO 0.0.0.0/0.
# Confira name/region, IAM, 1 worker, NAT Disable, SSH false.
eksctl create cluster -f aws/eksctl-cluster.yaml --dry-run > aws/eksctl-dry-run.yaml
# Revise o arquivo gerado; dry-run não é plano de custos nem garante sucesso.
# SOMENTE quando concordar com os custos:
eksctl create cluster -f aws/eksctl-cluster.yaml
aws eks update-kubeconfig --name "$CLUSTER" --region "$AWS_REGION" \
  --alias "$CLUSTER"
export KUBE_CONTEXT="$CLUSTER"
kubectl --context "$KUBE_CONTEXT" get nodes -o wide
aws eks describe-cluster --name "$CLUSTER" --region "$AWS_REGION" \
  --query 'cluster.resourcesVpcConfig.{public:endpointPublicAccess,private:endpointPrivateAccess,cidrs:publicAccessCidrs,vpc:vpcId}' --output table
```
Espere 1 node Ready. Se o IP mudou, atualize somente o CIDR correto pela configuração/API. Não abra SSH nem NodePort. Verifique no console VPC que as sub-redes públicas têm rota IGW e auto-assign public IPv4, e SG sem entrada pública. O endpoint **Kubernetes** usa privateAccess para workers e acesso público restrito ao /32 do administrador. A aplicação é ClusterIP e não fica pública. A conta previamente usou endpoint somente privado; se quiser repetir este modelo, mantenha publicAccess false, retire publicAccessCIDRs e faça kubectl a partir de rede VPC autorizada (VPN ou host administrativo SSM com role de lab e acesso EKS). Não aplique o exemplo de endpoint público se isso contrariar sua política. Não há host SSM automaticamente neste template. Em template privado, o computador fora da VPC não terá acesso ao endpoint; a saída HTTPS do agente continua necessária. A VPC precisa de pelo menos duas AZs; só um worker custa menos mas não tolera falha de node. Respeite EKS RBAC e IAM.

## 3. ECR privado e imagem imutável (AÇÃO COBRÁVEL)

O node precisa de permissão de ECR pull via node IAM role (eksctl normalmente prepara role; verifique). GetAuthorizationToken exige Resource "*"; restrinja BatchGetImage, GetDownloadUrlForLayer e BatchCheckLayerAvailability ao ARN do repo de lab quando compatível. Não altere role compartilhada. O principal que publica precisa de ECR push no repo; auth token expira em 12h. Nenhuma chave no Git. No Mac ARM, o buildx força amd64 para este worker x86_64. Em Docker Desktop, confirme emulação disponível.
```bash
ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
REGISTRY="$ACCOUNT_ID.dkr.ecr.$AWS_REGION.amazonaws.com"
IMAGE="$REGISTRY/$REPO"
# repo exclusivo novo; não use repo compartilhado
aws ecr create-repository --region "$AWS_REGION" --repository-name "$REPO" \
  --image-tag-mutability IMMUTABLE \
  --encryption-configuration encryptionType=AES256 \
  --tags Key=Project,Value=harness-course Key=Purpose,Value=disposable-training
aws ecr get-login-password --region "$AWS_REGION" | \
  docker login --username AWS --password-stdin "$REGISTRY"
# Tag única: SHA + timestamp; não reutilize tag imutável.
git status --short
# Pare se houver mudanças não commitadas.
TAG="$(git rev-parse --short HEAD)-$(date -u +%Y%m%d%H%M%S)"
# Crie e faça commit do código antes; build de alterações não commitadas perde rastreabilidade.
docker buildx build --platform linux/amd64 --push -t "$IMAGE:$TAG" .
DIGEST=$(aws ecr describe-images --repository-name "$REPO" --region "$AWS_REGION" \
  --image-ids imageTag="$TAG" --query 'imageDetails[0].imageDigest' --output text)
printf 'Image: %s@%s\n' "$IMAGE" "$DIGEST"
```
Use basic scanning se já habilitado ou autorizado; enhanced/Inspector pode cobrar. Não altere configuração global de scanning sem entender outros repositórios. Não use `kind load docker-image` em EKS. Se ImagePullBackOff, confira digest, região, role de node, arquitetura e egress.

## 4. Manifests: mesmos recursos, destino diferente

Edite **somente** `gitops/overlays/eks-dev/kustomization.yaml` e `eks-stage/kustomization.yaml`. Troque placeholders por valores do comando anterior (nenhum segredo no path):
```yaml
images:
  - name: harness-course-api
    newName: ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/harness-course-eks-api
    digest: sha256:DIGEST_REAL_SEM_PREFIXO
```
Remova `newTag` da definição anterior. DIGEST já inclui prefixo sha256:; copie o valor completo sem duplicar. Não altere base para usar ECR, pois kind continua usando imagem local. O overlay EKS referencia dev/stage para herdar réplica e config. `kubectl kustomize gitops/overlays/eks-dev` e `kubectl kustomize gitops/overlays/eks-stage` para conferir imagem e namespace nos dois. Se usar GitOps, commit/push antes de sincronizar (repo privado). Se quiser dev e stage com valores diferentes para AWS vs kind, adicione patch de réplicas no próprio overlay EKS.
```bash
export LAB_OVERLAY=gitops/overlays/eks-dev
kubectl --context "$KUBE_CONTEXT" get nodes
kubectl kustomize "$LAB_OVERLAY"
# APENAS sem controller GitOps para esses objetos:
kubectl --context "$KUBE_CONTEXT" apply -k "$LAB_OVERLAY"
kubectl --context "$KUBE_CONTEXT" -n harness-dev rollout status deploy/harness-api --timeout=180s
kubectl --context "$KUBE_CONTEXT" -n harness-dev get pods -w
# Outro terminal (mesmo profile/região e contexto):
kubectl --context harness-course-eks -n harness-dev port-forward svc/harness-api 8080:8080
# Terceiro terminal:
bash scripts/smoke.sh
```
Espere Ready 1/1 e smoke positivo. Use `gitops/overlays/eks-stage` para stage e namespace harness-stage; promova o mesmo digest, não rebuild. Escale editando `gitops/overlays/dev/kustomization.yaml` (herdado), ou adicione override no overlay EKS; commit + Sync para GitOps, apply -k apenas no modo manual. 1→3→1. Observe events, Deployment e ReplicaSet. Se falhar, restaure digest anterior no Git. Se experimento de imagem inválida, troque temporariamente **digest por newTag inexistente** no overlay EKS próprio, reverte esse commit, não toque em base. 3 pods no mesmo worker não são alta disponibilidade de node.

## 5. Harness/Argo CD — mesmos passos, contextos separados

1. Harness Deployments > GitOps/Agents > New Agent (rótulos podem variar). Selecione nome distinto `harness-course-eks-agent`; baixe manifesto gerado e guarde fora do repo. Revise versões e permissões e aplique somente ao contexto EKS lab: `kubectl --context harness-course-eks apply -f CAMINHO_LOCAL_DO_MANIFESTO`. Não armazene token no Git; configure egress HTTPS ao SaaS e Git.
2. Verifique pods do agente no namespace indicado na instalação, status Connected, e cadastre o cluster in-cluster/servidor interno com esse agente. Restrinja RBAC: permissões necessárias para lab; não conceda administração AWS. Cadastre repository de manifests via credencial restrita; não confunda ECR com Git.
3. Application: nome harness-course-eks-dev, projeto lab, repo e revisão main, tipo Kustomize, path `gitops/overlays/eks-dev`, cluster EKS registrado, destino harness-dev. Inicialmente manual Sync; Diff → Sync → Healthy/Synced → árvore de recursos. Crie também harness-course-eks-stage, path gitops/overlays/eks-stage, destino harness-stage. Mantenha ambas em Sync manual durante os experimentos. Se não houver capacidade, registre stage como pendente. Acompanhe kubectl e resource tree. 
4. Para Argo CD independente, instale em EKS conforme guia anterior e use `examples/argocd-application.yaml` adaptando path, revision, URL e nome. Escolha **um** controller por Deployment; se ambos no cluster, namespaces/apps separados e capacity check.
5. CD direto: instale Delegate gerado pela UI no cluster escolhido, Kubernetes Connector via Delegate, teste conexão, ECR connector/credencial restrita se usar artifact discovery; Service + manifests que apontem para ECR/digest, Environment dev e Infrastructure namespace harness-direct. Rolling Deploy + Verification/Approval conforme disponibilidade. A imagem privada é puxada pelo node IAM role. Não deploy no mesmo objeto que GitOps reconcilia.
6. **Todas as abas de execução** e labs de código, CI, testes, segurança, OPA e governança permanecem; CI não exige EKS, e GitOps Tree não é a mesma visão de pipeline CD.

## 6. Limpeza (obrigatória)

Somente depois dos labs 34–45 e projeto final (ou se encerrar antecipadamente): exporte evidências, pare Java/port-forward e runs. Desative auto-sync/self-heal e outros triggers que poderiam recriar objetos. Inventarie recursos; remova somente Ingress, Service LoadBalancer e PVC de lab pelo fluxo do controlador responsável. Preserve controllers AWS de LB/CSI até confirmar remoção dos recursos correspondentes; PV com reclaimPolicy Retain pode deixar volume EBS, investigue pelo volumeHandle e tags. Não exclua volumes ou namespaces compartilhados. O lab padrão só usa ClusterIP e não tem PVC. Remova Applications exclusivas após confirmar escopo/cascata e depois Agent/Delegate; não elimine controllers necessários à limpeza cloud cedo.
```bash
aws sts get-caller-identity
kubectl --context "$KUBE_CONTEXT" get svc,ingress,pvc -A
# Confirme que recursos AWS de LB/PV já foram liberados, ou tratados explicitamente.
# Só então remova apps/agentes exclusivos e prossiga.
# Verifique nome e região, execute só para o EKS descartável criado pelo guia.
eksctl delete cluster --name "$CLUSTER" --region "$AWS_REGION" --wait
aws eks list-clusters --region "$AWS_REGION"
# Verifique que o repo é exclusivamente seu lab antes de remover.
aws ecr describe-repositories --repository-names "$REPO" --region "$AWS_REGION"
aws ecr delete-repository --repository-name "$REPO" --region "$AWS_REGION" --force
docker logout "$REGISTRY"
```
`--force` exclui TODAS as imagens do repo informado; só use depois de confirmar propriedade lab. Não apague repo Git. Console CloudFormation: confirme stacks eksctl-* do laboratório DELETE_COMPLETE, nenhuma DELETE_FAILED. Verifique EC2/ASG, EBS, ELB, ENI, NAT Gateway, public IPv4/EIP, VPC, log groups, ECR e roles exclusivos. Não exclua recursos por nome parecido. Se falhar, investigue dependências e aguarde a exclusão, não presuma custo zero. Billing/Cost Explorer e Budgets têm atraso; verifique novamente. Os comandos são instruções para você, não executados por mim.

## Referências
- [EKS pricing](https://aws.amazon.com/eks/pricing/)
- [EC2 T3](https://aws.amazon.com/ec2/instance-types/t3/)
- [VPC pricing](https://aws.amazon.com/vpc/pricing/)
- [EBS gp3](https://aws.amazon.com/ebs/volume-types/)
- [ECR pricing](https://aws.amazon.com/ecr/pricing/)
- [eksctl VPC](https://docs.aws.amazon.com/eks/latest/eksctl/vpc-configuration.html)
- [eksctl Cluster Access](https://docs.aws.amazon.com/eks/latest/eksctl/vpc-cluster-access.html)
- [eksctl dry run](https://docs.aws.amazon.com/eks/latest/eksctl/dry-run.html)
- [ECR on EKS](https://docs.aws.amazon.com/AmazonECR/latest/userguide/ECR_on_EKS.html)
- [Delete EKS](https://docs.aws.amazon.com/eks/latest/userguide/delete-cluster.html)
