# GitOps: Argo CD × Harness

Laboratório descartável e sem dados reais para visualizar Deployments, ReplicaSets e Pods em Kubernetes (testado em Amazon EKS).

## Estrutura

- `k8s/app.yaml`: Deployment NGINX e Service ClusterIP, com probes e recursos definidos.
- `argocd/access.yaml`: acesso somente ao namespace de workloads do Argo independente; sem tokens ou senhas.
- `argocd/application.yaml`: AppProject e Application com auto-sync para a trilha Argo.
- Harness GitOps: registre o mesmo repositório, branch `main`, diretório `k8s`, destino `pods-lab-harness`, política Manual + Auto-Create Namespace.

## Laboratório

**Não use em produção.** Use um cluster descartável, um contexto kubectl autorizado, e um namespace distinto por controlador. Em EKS privado, execute kubectl em uma máquina da VPC por Session Manager ou outro acesso privado autorizado. Não publique a API Kubernetes nem a UI administrativa.

### Argo CD independente no mesmo cluster de laboratório

Quando já existe uma distribuição Argo (por exemplo, Harness GitOps), não substitua suas CRDs, ClusterRoles ou ClusterRoleBindings com o install.yaml completo. Este exemplo usa o bundle namespace-only da mesma versão 3.5.6, CRDs compatíveis já instaladas, e RBAC local. Em cluster limpo, instale as CRDs oficiais compatíveis antes do bundle ou use o procedimento oficial de instalação padrão.

```sh
kubectl config current-context
kubectl create namespace argocd
kubectl create namespace pods-lab-argo
kubectl apply --server-side -n argocd -f \
  https://raw.githubusercontent.com/argoproj/argo-cd/v3.5.6/manifests/namespace-install.yaml
kubectl apply -f argocd/access.yaml
kubectl -n argocd patch configmap argocd-cm --type merge \
  -p '{"data":{"resource.respectRBAC":"normal"}}'
kubectl -n argocd rollout restart statefulset argocd-application-controller
kubectl apply -f argocd/application.yaml
kubectl -n argocd get pods
kubectl -n argocd get applications
kubectl -n pods-lab-argo get deploy,rs,pods
```

A interface nativa pode ser acessada com port-forward em terminal conectado ao cluster:
```sh
kubectl -n argocd port-forward svc/argocd-server 8080:443
```
Abra https://localhost:8080 no host do túnel; para o host remoto, use port forwarding autorizado do Session Manager. Obtenha a senha inicial usando o Argo CLI local, mantenha-a privada e troque-a no primeiro login.

### Harness GitOps

1. GitOps → Settings → Agents: instale o Agent com o assistente da sua conta. Confirme Healthy / Connected e in-cluster.
2. GitOps → Repositories → New Repository → Git → HTTPS → Anonymous.
3. Applications → New Application: operador Argo, Agent conectado, namespace de origem do agente, Service e Environment de laboratório.
4. Política Manual; marque Auto-Create Namespace. Use Repo ID já registrado, branch `main`, path `k8s`.
5. Destination: in-cluster, namespace `pods-lab-harness`. Finish → Sync → Synchronize.
6. Em Resource View, observe Application, Service, Deployment, ReplicaSet e Pod.

### Ver pods subindo e sumindo

- **1 réplica:** o manifesto inicial tem `replicas: 1`.
- Edite o mesmo campo para 3, faça um commit/PR e merge. Harness: Hard Refresh se necessário, Sync; Argo: auto-sync neste exemplo.
- Confira 3/3 no Deployment e três pods com `kubectl get pods -w` no namespace de cada app.
- Reverta o commit (ou novo commit com 1) e sincronize. Kubernetes remove dois pods excedentes.
- Alterar somente o número de réplicas não cria um novo ReplicaSet; alterar o template (por exemplo a anotação lab.version) provoca RollingUpdate. O Kubernetes controla os pods, o GitOps reconcilia Git e recursos.

**Commits do teste de escala no lab:** `990de41` (1), `e794c20` (3), `be04528` (1). O Argo independente também foi exercitado usando as revisões Git existentes (3 → main com 1). Não é necessário alterar Git para reproduzir: configure a revisão histórica de uma Application de teste, depois volte para main.

### Referências

- [Argo CD: instalação](https://argo-cd.readthedocs.io/en/stable/operator-manual/installation/)
- [Argo CD: configuração declarativa](https://argo-cd.readthedocs.io/en/stable/operator-manual/declarative-setup/)
- [Harness GitOps](https://developer.harness.io/docs/continuous-delivery/gitops/)
- [Amazon EKS](https://docs.aws.amazon.com/eks/latest/userguide/what-is-eks.html)

Remova o laboratório após o estudo e confirme a exclusão de recursos AWS tarifados.
