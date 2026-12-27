# Project Estimator

Protótipo Spring Boot com PostgreSQL. O painel oferece status do serviço e uma área de manutenção; **o cálculo de estimativas ainda não está implementado**.

## Acesso pelo site

O acesso de manutenção usa o login GitHub do painel em `https://anthonyengsoft.com.br/login.php`. O portal valida a sessão e permite somente as contas configuradas como `GITHUB_ADMIN_LOGIN` e `GITHUB_PROFESSIONAL_LOGIN` no site. A aplicação não mostra formulário de login: sem uma sessão autorizada, redireciona para o portal do site.

O portal emite um ticket HMAC de uso único, válido por 90 segundos. O Estimator troca esse ticket por um token de acesso de curta duração; tickets usados são registrados no PostgreSQL e recusados em reutilizações. Não compartilhe o link com `#ticket=...` que aparece momentaneamente durante a autenticação.

## Deploy temporário no Render

1. Aplique o Blueprint `render.yaml` deste repositório, selecionando os serviços gratuitos `anthony-project-estimator-demo` e `anthony-project-estimator-db`.
2. O Blueprint cria o grupo de ambiente `project-estimator-sso` e gera nele um segredo Base64 aleatório de 32 bytes; o serviço do Estimator usa esse grupo automaticamente.
3. Anexe o mesmo grupo `project-estimator-sso` ao serviço web existente do site `meu-site`. Não copie nem coloque o segredo no GitHub.
4. Confirme no serviço do site que `GITHUB_ADMIN_LOGIN` e `GITHUB_PROFESSIONAL_LOGIN` estão preenchidos com os logins GitHub corretos e diferentes entre si.
5. O admin do painel deve autorizar o primo em **Usuários** como **Profissional**. Após o deploy e a configuração, ambos poderão entrar pelo painel ou pela URL direta `/login.php`.

O Render pode demorar a iniciar o serviço gratuito depois de inatividade. O PostgreSQL gratuito expira após 30 dias e os dados são apagados após o período de recuperação; não use este ambiente para dados importantes ou produção. Configure um limite de gastos adequado no Render se houver uma forma de pagamento associada à conta.

## Execução local

O login de produção depende do painel GitHub do site e do segredo compartilhado no Render. Para executar os testes, use Java/Maven do wrapper e PostgreSQL temporário/local; as credenciais de teste são definidas somente nas configurações de teste.

```powershell
cd backend
.\mvnw.cmd test
```

O serviço fornece `GET /api/health`. Os demais endpoints exigem autenticação SSO; login/senha HTTP Basic não é aceito.
