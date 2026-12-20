# Harness Course API — edição revisada (20/12/2026)

Java 21 · Spring Boot 4.1.4 · Maven 3.9.16 · Docker · kind OU EKS. Aplicação fictícia, não bancária real. Execute em Bash Linux/macOS/WSL, usando conta pessoal e repositório privado vazio. Não marque README, licença ou .gitignore no formulário (o ZIP inclui README e .gitignore; não foi atribuída licença para publicação). Nunca use credenciais reais em arquivos. Não recrie recursos já existentes sem identificar propriedade.

## 0. Sequência de estudo
LAB 01–05 → 05B (projeto/connector) → 08–09 + 09B (CI/trigger) → 06–07 (PR/proteção) → 10–23 (execução e segurança) → escolha A ou B abaixo → 24–32 (CD/GitOps) → 34–45 (operação e módulos) → projeto final → 45B (limpeza). Os números históricos foram preservados para rastreio; siga a ordem do PDF V2.

## 1. Pré-requisitos e caminho feliz (LAB 02, 09, 11, 17–18)
```bash
java -version
mvn -version
git --version
docker version
kubectl version --client
curl --version
python3 --version
# A: kind version; B: aws --version; eksctl version
mvn -B clean verify
ls target/surefire-reports/
ls target/site/jacoco/
```
Maven 3.9.16 no local e CI. Aceite inicial: BUILD SUCCESS, quatro testes originais (conte os XML JUnit), JaCoCo HTML e XML. Se adicionar testes, atualize expectativa ou use branch isolada. Não confunda JUnit com cobertura; publique os arquivos explicitamente por mecanismo suportado ou registre Coverage sem dados. Em política de PR, não use resultado local para substituir CI exigida. Versões novas precisam de novo verify.

### Controle negativo (LAB 12)
```bash
if mvn -B -Dlab.fail=true verify; then
  echo "ERRO: falha deliberada não ocorreu" >&2
  exit 1
fi
mvn -B clean verify
```
Use apenas clone descartável da pipeline Inline para esse comando, nunca na principal. Framework: falha esperada em QuoteTest; não aceite erro de dependência/rede como a falha pedagógica.

### HTTP real
```bash
java -jar target/harness-course-api.jar
```
Processo bloqueante. Em outro terminal, `bash scripts/smoke.sh http://localhost:8080 false v1`. Valida readiness UP, APP_VERSION v1, taxa de 2,5% (fee 2.50 para amount 100), receiptEnabled false e retorno 400. Pare Java (Ctrl+C) antes de usar porta 8080 em port-forward. Com stage, passe true no segundo argumento. 

## 2. Git, projeto e CI (LAB 04–09B, 06–07)
Na raiz descompactada, com GitHub ou Harness Code Repository vazio e privado. Use SSH/credential helper, nunca token na URL.
```bash
git init -b main
git config --local user.name "Seu Nome"
git config --local user.email "voce@exemplo.com"
git add .
git commit -m "Initial training API"
read -r -p "Clone URL do repo privado: " REPO_URL
git remote add origin "$REPO_URL"
git push -u origin main
```
Harness: selecione Organization autorizada; Projects > New Project, nome Harness Course, identifier harness_course; anote org e project IDs. Resources/Connectors > New Connector > GitHub (ou origem suportada); acesso ao repo lab, Test Connection. Registry connector adicional só se necessário.
Builds > Pipelines > Create (Inline); Build stage > Clone Codebase; selecione codebase/connector/repo; Configure build como runtime input. Em Cloud Linux/Amd64, Run com Maven público, comando mvn -B verify e Reports JUnit target/surefire-reports/*.xml. Em examples/ci-cloud.yaml substitua PROJECT_ID, ORG_ID, GIT_CONNECTOR_ID, REPO_NAME; valide no Studio. Cloud tem franquia/custo, não exige EKS. Se indisponível, rode local e marque CI SaaS pendente.
Faça Run inicial: Build Type Branch/main. Em Triggers > New Trigger > Pull Request, selecione provedor/repo, eventos de abertura e atualização e filtro da branch alvo main. Na configuração de inputs do trigger, escolha Build Type Pull Request e mapeie número da PR pelo payload/expressão sugerida pela UI. Não fixe Branch/main como codebase da PR. Reveja o YAML/exporte; valide execução com o commit da PR (ou merge candidate explicitamente documentado pelo provedor). Configure integração de status/check suportada; não presuma que o run gera check GitHub.
```bash
git switch -c feature/receipt
printf '\nTreino de revisão.\n' >> README.md
git add README.md
git commit -m "Practice pull request"
git push -u origin feature/receipt
```
Crie PR para main; se aberta antes do trigger, gere novo evento (push autorizado na branch ou reabrir). Confira run, commit, JUnit, status no provedor. Só então configure check obrigatório para nome efetivamente publicado. Solo: PR + check, sem exigir aprovador inexistente; se houver regra corporativa, não burle. Proibido executar PR de fork não confiável em runtime privilegiado, delegate interno ou com secrets. Use aprovação/isolamento antes de execução.
Input set: crie main-ci preenchendo apenas Build Type Branch/main declarados em runtime. LAB 10: execute duas vezes mesma revisão; compare cache se habilitado. LAB 12: clone falha; delete clone após evidência.

## 3. Artefatos, qualidade e segurança (LAB 13–23; antes de cluster)
```bash
docker build -t harness-course-api:v1 .
docker image inspect harness-course-api:v1 --format '{{.Id}} {{json .RepoDigests}}'
```
Image ID local não é digest do manifesto no registry. RepoDigests pode estar vazio; registre tag + ID. Para ECR, use digest de manifesto/índice retornado pelo registry; imageID de runtime pode representar manifesto de plataforma. APP_VERSION é env de app, não prova do artefato. Em ARM, build nativo no kind; buildx amd64 no EKS x86_64.
Com imagem criada: `trivy image --severity HIGH,CRITICAL --exit-code 1 harness-course-api:v1` (banco atualizado; só imagem própria), `syft harness-course-api:v1 -o cyclonedx-json=sbom.json`. Saída local não preenche abas STO/SCS automaticamente. OPA 1.x: `opa eval --format pretty -d policy/deployment.rego -i policy/deny.json 'data.lab.deployment.deny'` → 2 razões; allow.json → []. Fixtures não são payload Harness. Terraform: em terraform/, init; plan -var replicas=3 (terraform_data sem AWS, não execute apply). Anote execução, SHA, testes, scan/SBOM e pendências; não copie dados de run histórico.

## 4. Escolha uma trilha (ANTES do LAB 24)
### A — kind (LAB 33)
```bash
kind get clusters
# Crie se não existir; se existir, só use após confirmar que é seu lab.
kind create cluster --name harness-course
export KUBE_CONTEXT=kind-harness-course
export DEV_OVERLAY=gitops/overlays/dev
export STAGE_OVERLAY=gitops/overlays/stage
kubectl --context "$KUBE_CONTEXT" get nodes
kind load docker-image harness-course-api:v1 --name harness-course
```
Se preferir GitOps puro, vá à seção 5 antes de aplicar. Para modo manual sem controlador:
```bash
kubectl --context "$KUBE_CONTEXT" apply -k "$DEV_OVERLAY"
kubectl --context "$KUBE_CONTEXT" apply -k "$STAGE_OVERLAY"
```
### B — EKS (LAB 33B-1–6)
Não precisa criar kind. Leia aws/README.md: orçamento, versão standard, conta/CIDR, cluster, ECR, build e digest nos dois overlays. Defina em cada terminal KUBE_CONTEXT=harness-course-eks, DEV_OVERLAY=gitops/overlays/eks-dev, STAGE_OVERLAY=gitops/overlays/eks-stage. Não execute comandos de criação sem aceitar custos. Não destrua EKS até 45B.

## 5. Applications e operação (LAB 24–44)
Em Harness, Deployments/GitOps > Agents > New Agent. Crie só para o cluster escolhido. Guarde manifesto gerado fora do Git, revise RBAC, aplique com --context "$KUBE_CONTEXT"; confirme pods e Connected. Registre cluster in-cluster e repo privado via Agent, teste conexões. Crie duas Applications distintas por trilha: dev (DEV_OVERLAY, harness-dev) e stage (STAGE_OVERLAY, harness-stage), repo, main e tipo Kustomize. Inicialmente Sync manual; Diff → Sync → Healthy/Synced. Nunca use apply concorrente. Para Argo CD independente, use examples/argocd-application.yaml (troque URL, paths se EKS; instale Argo antes). Não deixe os dois serem donos dos mesmos objetos. CD direto usa Delegate, connector Kubernetes, Service, Environment/Infrastructure e namespace exclusivo (harness-direct); não é GitOps.
```bash
kubectl kustomize "$DEV_OVERLAY"
kubectl kustomize "$STAGE_OVERLAY"
kubectl --context "$KUBE_CONTEXT" -n harness-dev rollout status deploy/harness-api --timeout=180s
kubectl --context "$KUBE_CONTEXT" -n harness-dev get pods -o wide
kubectl --context "$KUBE_CONTEXT" -n harness-dev get pods -w
```
Em outro terminal, mesmo KUBE_CONTEXT: `kubectl --context "$KUBE_CONTEXT" -n harness-dev port-forward svc/harness-api 8080:8080`; terceiro terminal `bash scripts/smoke.sh`. Para stage use porta 8081, `bash scripts/smoke.sh http://localhost:8081 true v1`. Stage já tem patch por nome de FEATURE_RECEIPT; dev false. Não duplique chave patches. Essa flag é configuração por rollout, não FME remoto.
Escala 1→3→1: altere count em gitops/overlays/dev/kustomization.yaml (herdado por eks-dev; se ambos ativos, isole o overlay ou fixe revisão); commit, push e Sync dev, ou apply -k sem GitOps. Confira Deployment Available e get pods -o wide. Observe imagem desejada e imageID/UID:
```bash
kubectl --context "$KUBE_CONTEXT" -n harness-dev get deploy harness-api -o jsonpath='{.spec.template.spec.containers[0].image}{"\n"}'
kubectl --context "$KUBE_CONTEXT" -n harness-dev get pods -l app=harness-api -o custom-columns=NAME:.metadata.name,NODE:.spec.nodeName,IMAGE:.spec.containers[0].image,IMAGEID:.status.containerStatuses[0].imageID,UID:.spec.securityContext.runAsUser
```
Falha deliberada: branch exclusiva, auto-sync de ambos desligado, a Application dev deve apontar explicitamente para essa branch (e voltar a main no final). kind: defina images no overlay dev com newTag inexistente, não no base. EKS: SOMENTE eks-dev; retire digest e defina newTag: nao-existe. Renderize e confira referência. Não sincronize stage. Observe events, describe, rollout, restaure revision/commit e sync ou apply; confirme smoke. Não faça merge da branch ruim.
Módulos opcionais: OPA/Terraform local, DB SQL apenas PostgreSQL descartável, flag via env, Chaos pelo delete de um Pod com 3 Ready e retorno para 1; exporte evidência. Não confunda simulação com integração SaaS.

## 6. Projeto final e limpeza (45B)
Salve fora do repo/cluster: versões, SHA, JUnit/JaCoCo, imagem ID/digest, smoke dev/stage, árvores e logs, observação 1→3→1, plano rollback/cutover, pendências. Desative triggers e auto-sync, pare port-forward; remova somente apps/recursos de lab. Agent e Delegate quando não mais usados. kind: `kind delete cluster --name harness-course` (só o seu). EKS: siga seção 6 de aws/README.md; verifique custos e inventário, mantenha controllers cloud até liberar LB/PV. Não remova credenciais, volumes ou recursos compartilhados.

## Mapa de arquivos e validação
- pom.xml, src/, Dockerfile, scripts/smoke.sh: LAB 09–20, 33, 34–35.
- examples/ci-cloud.yaml: LAB 09; examples/argocd-application.yaml: LAB 28.
- gitops/base e overlays: LAB 28–35; aws/: LAB 33B e 45B.
- policy/: LAB 15; terraform/: 22/42; db/: 43; tools/DomainSmoke.java: teste Java independente.
- MANIFEST.sha256: integridade interna dos arquivos (exceto o próprio manifesto). O hash do ZIP completo fica no PDF; não é possível embutir o próprio hash no ZIP.
- VALIDACAO.md: testes efetivamente realizados e pendentes. Nenhuma infraestrutura nova foi criada.
