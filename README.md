# E-Commerce Full Stack

Projeto de portfólio: loja virtual com backend Java/Spring Boot e frontend React, usando PostgreSQL, Redis e RabbitMQ.

> **Status:** Etapa 2 (Catálogo) concluída. Veja o plano completo em `docs/PLANO-ARQUITETURA.md`.

## Tecnologias

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Web MVC, Data JPA, Security (JWT/OAuth2 Resource Server), Validation, Actuator, Flyway |
| Dados | PostgreSQL 17 (pg_trgm para busca), Redis 7.4 (cache), RabbitMQ 4 (mensageria) |
| Frontend | React, Vite, React Router, Axios, CSS |
| Documentação da API | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, Spring Boot Test, Testcontainers |
| Infraestrutura | Docker, Docker Compose (AWS prevista para a Etapa 7) |

## Estrutura de pastas

```
ecommerce/
├── backend/                 API Spring Boot (Maven)
│   └── src/main/java/com/portfolio/ecommerce
│       ├── catalog              categorias, produtos, filtros, imagens e cache do catálogo
│       ├── common               exceções (ProblemDetail), paginação e utilitários
│       ├── config               CORS, cache Redis, storage de imagens, OpenAPI, relógio
│       ├── auth                 cadastro, login, refresh, logout
│       ├── user                 usuários, endereços e perfil
│       ├── messaging            exchanges do RabbitMQ
│       └── security             SecurityFilterChain, JWT, revogação de tokens (Redis)
├── frontend/                React + Vite
├── docs/                    plano de arquitetura
├── docker-compose.yml       PostgreSQL, Redis, RabbitMQ, Mailpit
└── .env.example
```

## Pré-requisitos

- JDK 21
- Maven 3.9+ (o IntelliJ já traz um)
- Node.js 20+ e npm
- Docker Desktop **em execução** (infraestrutura local e testes com Testcontainers)

## Como executar (desenvolvimento)

1. **Variáveis de ambiente** (o `.env` é lido pelo Docker Compose **e** pelo backend no perfil `dev`)
   ```powershell
   Copy-Item .env.example .env     # Windows (PowerShell)
   ```
   ```bash
   cp .env.example .env            # Linux / macOS
   ```
2. **Infraestrutura**
   ```bash
   docker compose up -d
   docker compose ps        # todos devem ficar "healthy"
   ```
3. **Backend** (perfil `dev` é o padrão)
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   - Swagger UI: http://localhost:8080/swagger-ui.html
   - Health: http://localhost:8080/actuator/health
4. **Frontend**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Abra http://localhost:5173. A home lista os destaques, o catálogo fica em `/catalogo` e cada produto em `/produtos/{slug}`. Crie uma conta em `/cadastro` ou entre em `/login`; o perfil fica em `/perfil`.

Serviços auxiliares: console do RabbitMQ em http://localhost:15672 e caixa de e-mails (Mailpit) em http://localhost:8025.

## Variáveis de ambiente

| Variável | Uso | Padrão no perfil dev |
|---|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` | container do PostgreSQL **e** conexão do backend em `dev` | ver `.env.example` |
| `REDIS_PASSWORD` | container do Redis | `redis_dev` |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | container do RabbitMQ | `ecommerce` / `rabbit_dev` |
| `CORS_ALLOWED_ORIGINS` | origens aceitas pela API (vírgula) | `http://localhost:5173` |
| `JWT_SECRET` | segredo HS256 dos access tokens | valor de desenvolvimento do `.env.example` |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | criam o primeiro usuário `ADMIN` no startup, se ambos estiverem definidos e o e-mail ainda não existir | vazio (seed desativado) |
| `STORAGE_LOCAL_DIR` | diretório local das imagens de produtos, servido em `/uploads` | `uploads` (relativo a `backend/`) |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `RABBITMQ_HOST`... | backend; **obrigatórias** no perfil `prod`, sem padrão | apontam para localhost |

O arquivo `.env` está no `.gitignore`. Os valores do `.env.example` servem só para a máquina local.

Para criar o administrador local, defina `ADMIN_EMAIL` e `ADMIN_PASSWORD` no `.env` (ou exporte as variáveis) antes de subir o backend. Sem essas variáveis, nenhum admin é criado.

## Testes

```bash
cd backend
mvn test
```

Os testes de integração sobem PostgreSQL, Redis e RabbitMQ reais via Testcontainers, então o Docker precisa estar rodando. Eles verificam:

- Flyway aplicando as migrations;
- `/actuator/health` com `db`, `redis` e `rabbit` em `UP`;
- cache gerenciado pelo Redis e exchanges declaradas no RabbitMQ;
- formato `ProblemDetail` para 400, 404, 409, 403 e 500 (sem vazar detalhes internos);
- 401 sem credenciais, rotas públicas e CORS (origem permitida e não permitida);
- cadastro, login, refresh, logout e rotas protegidas por JWT;
- revogação do access token (denylist no Redis) e do refresh token no logout;
- perfil, troca de senha e CRUD de endereços do usuário autenticado;
- seed do administrador a partir de `ADMIN_EMAIL`/`ADMIN_PASSWORD`;
- catálogo: CRUD administrativo, busca por nome/descrição, filtros combinados, ordenação e paginação;
- invalidação dos caches Redis após alterações de categorias/produtos;
- upload de imagem validado pelo conteúdo real (JPEG/PNG/GIF), armazenado e removido do disco.

## API

Autenticação (`register`, `login` e `refresh` são públicos; `logout` exige access token):

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/auth/register` | Cadastro (retorna tokens + usuário) |
| POST | `/api/auth/login` | Login (retorna tokens + usuário) |
| POST | `/api/auth/refresh` | Renova o access token com o refresh token |
| POST | `/api/auth/logout` | Revoga access (denylist Redis) e refresh |

Usuários (requer `Authorization: Bearer <accessToken>`):

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/users/me` | Perfil do usuário autenticado |
| PUT | `/api/users/me` | Atualiza nome/e-mail |
| PUT | `/api/users/me/password` | Troca a senha |
| GET | `/api/users/me/addresses` | Lista endereços |
| POST | `/api/users/me/addresses` | Cria endereço |
| PUT | `/api/users/me/addresses/{id}` | Atualiza endereço |
| DELETE | `/api/users/me/addresses/{id}` | Remove endereço |
| POST | `/api/users/me/addresses/{id}/default` | Define endereço padrão |

O access token expira em 15 min; o refresh token é opaco (7 dias, com rotação) e fica no Redis. No logout, o access token vai para uma denylist no Redis pelo tempo restante.

Catálogo público:

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/categories` | Categorias ativas |
| GET | `/api/products` | Lista paginada; aceita `q`, `category`, `minPrice`, `maxPrice`, `featured`, `page`, `size` e `sort` |
| GET | `/api/products/featured` | Até 12 produtos em destaque |
| GET | `/api/products/{slug}` | Detalhe do produto por slug |

A listagem devolve `{ content, page, size, totalElements, totalPages, first, last }`. Valores de `sort`: `newest`, `oldest`, `price-asc`, `price-desc`, `name-asc`, `name-desc`. A busca `q` usa `pg_trgm` sobre nome e descrição.

Administração do catálogo (requer `ROLE_ADMIN`; até o painel da Etapa 6, o uso é pelo Swagger):

| Método | Rota | Descrição |
|---|---|---|
| GET / POST | `/api/admin/categories` | Lista todas / cria categoria |
| GET / PUT / DELETE | `/api/admin/categories/{id}` | Detalhe / atualiza / exclui categoria |
| GET / POST | `/api/admin/products` | Lista com filtros administrativos / cria produto |
| GET / PUT / DELETE | `/api/admin/products/{id}` | Detalhe / atualiza / exclui produto |
| POST | `/api/admin/products/{id}/images` | Envia imagem (`multipart/form-data`: `file`, `altText`) |
| DELETE | `/api/admin/products/{id}/images/{imageId}` | Remove imagem e apaga o arquivo |

As imagens aceitas são JPEG, PNG e GIF (tipo detectado pelos bytes, não pelo `Content-Type`), com limite de 5 MB. O armazenamento local fica em `STORAGE_LOCAL_DIR` e é servido em `/uploads/**`; a porta `ImageStorage` permite trocar por S3 sem alterar os serviços.

### Cache (Redis)

| Chave | Conteúdo | TTL |
|---|---|---|
| `ecommerce::categories::active` | categorias ativas | 6 h |
| `ecommerce::featured-products::home` | destaques da home | 10 min |
| `ecommerce::products::{slug}` | detalhe do produto | 30 min |

Criações, atualizações e exclusões administrativas invalidam os caches afetados. Listagens paginadas com filtros não são cacheadas: o índice trigram resolve a consulta.

## Telas (frontend)

| Rota | Tela | Acesso |
|---|---|---|
| `/` | Home: destaques e navegação por categoria | público |
| `/catalogo` | Catálogo: busca, categorias, preço, ordenação e paginação | público |
| `/produtos/:slug` | Detalhe do produto, galeria de imagens e estoque | público |
| `/status` | Estado real do backend (`/actuator/health`) | público |
| `/login` | Login | público |
| `/cadastro` | Cadastro | público |
| `/perfil` | Perfil: dados, senha e endereços | autenticado |

O `AuthContext` mantém a sessão em memória e o `axios` renova o access token automaticamente ao receber 401. Rotas privadas usam `ProtectedRoute`; o `AdminRoute` já está pronto para o painel da Etapa 6.

## Roadmap

| Etapa | Conteúdo | Status |
|---|---|---|
| 0 | Fundação | concluída |
| 1 | Autenticação e usuários | concluída |
| 2 | Catálogo, imagens, busca e cache | concluída |
| 3 | Carrinho | pendente |
| 4 | Pedidos, estoque, Outbox e RabbitMQ | pendente |
| 5 | Pagamentos simulados e notificações | pendente |
| 6 | Painel administrativo | pendente |
| 7 | Docker completo e AWS | pendente |
| 8 | Documentação final | pendente |

## Solução de problemas

**`password authentication failed for user "ecommerce"` (SQL State 28P01)** — o backend chegou a *um* PostgreSQL, mas as credenciais não batem. Causas comuns:

1. **Volume antigo:** o container só aplica `POSTGRES_PASSWORD` na primeira criação do volume. Se você mudou a senha depois, o banco guarda a antiga. Sem apagar dados:
   ```powershell
   docker compose exec postgres psql -U ecommerce -d ecommerce -c "ALTER USER ecommerce PASSWORD 'SENHA_DO_SEU_.env'"
   ```
2. **Outro PostgreSQL usando a porta 5432** (instalação nativa no Windows). Veja quem está na porta:
   ```powershell
   Get-NetTCPConnection -LocalPort 5432 -State Listen | Select-Object LocalAddress, OwningProcess
   Get-Process -Id <OwningProcess>
   ```
   Se não for o Docker, defina `POSTGRES_PORT=5433` no `.env` e rode `docker compose up -d` de novo.
3. **Teste a credencial do container** (autentica por TCP, como o backend faz):
   ```powershell
   docker compose exec -e PGPASSWORD=ecommerce_dev postgres psql -h 127.0.0.1 -U ecommerce -d ecommerce -c "select 1"
   ```
