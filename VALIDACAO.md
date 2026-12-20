# Validação da edição 2 — 20/12/2026

**Executado neste ambiente:**
- JDK 21: compilação real de QuoteService e DomainSmoke; cinco checks OK.
- 12 arquivos YAML/template analisados sem chaves duplicadas; XML do POM e JSON de fixtures legíveis.
- Bash -n em smoke.sh; servidor HTTP local de fixtures, **não Spring Boot**: dev e stage positivos; cinco casos negativos rejeitados (fee, readiness, versão, receipt, HTTP inválido).
- Inspeção estática: duas Argo Applications, patch stage por nome, dev false, herança dos overlays EKS e UID 10001.

**Pendente:** Maven/Spring Boot/JUnit/JaCoCo completos com novos pins; Docker, Kustomize real, kind, EKS/ECR, OPA, Terraform, Trivy/Syft e execução de pipeline/Agent no Harness. Ferramentas não disponíveis neste ambiente. Não houve provisionamento AWS. Não afirmar compatibilidade completa ou testes SaaS realizados.

**Aceite do aluno:** mvn -B clean verify (4 testes originais), comando lab.fail falhando em QuoteTest, retorno a verify verde; render dos 4 overlays, stage true e dev false; smoke da API real; OPA deny 2 razões e allow vazio; fluxo 1→3→1 e recuperação; verificação de custos/limpeza para EKS. Compare MANIFEST.sha256 com sha256sum -c MANIFEST.sha256 após extrair ZIP.
