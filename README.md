# E-Commerce Full Stack

Projeto de portfólio: loja virtual com backend Java/Spring Boot e frontend React, usando PostgreSQL, Redis e RabbitMQ.

> **Status:** Etapa 0 (Fundação) concluída. Veja o plano completo em `docs/PLANO-ARQUITETURA.md`.

## Tecnologias

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Web MVC, Data JPA, Security, Validation, Actuator, Flyway |
| Dados | PostgreSQL 17, Redis 7.4 (cache), RabbitMQ 4 (mensageria) |
| Frontend | React, Vite, React Router, Axios, CSS |
| Documentação da API | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, Spring Boot Test, Testcontainers |
| Infraestrutura | Docker, Docker Compose (AWS prevista para a Etapa 7) |

## Estrutura de pastas

```
ecommerce/
├── backend/                 API Spring Boot (Maven)
│   └── src/main/java/com/portfolio/ecommerce
│       ├── common/exception     exceções de domínio e tratamento global (ProblemDetail)
│       ├── config               CORS, cache, OpenAPI, relógio
│       ├── messaging            exchanges do RabbitMQ
│       └── security             SecurityFilterChain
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
   Abra http://localhost:5173. A página mostra o estado real do backend.

Serviços auxiliares: console do RabbitMQ em http://localhost:15672 e caixa de e-mails (Mailpit) em http://localhost:8025.

## Variáveis de ambiente

| Variável | Uso | Padrão no perfil dev |
|---|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` | container do PostgreSQL **e** conexão do backend em `dev` | ver `.env.example` |
| `REDIS_PASSWORD` | container do Redis | `redis_dev` |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | container do RabbitMQ | `ecommerce` / `rabbit_dev` |
| `CORS_ALLOWED_ORIGINS` | origens aceitas pela API (vírgula) | `http://localhost:5173` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `RABBITMQ_HOST`... | backend; **obrigatórias** no perfil `prod`, sem padrão | apontam para localhost |

O arquivo `.env` está no `.gitignore`. Os valores do `.env.example` servem só para a máquina local.

## Testes

```bash
cd backend
mvn test
```

Os testes de integração sobem PostgreSQL, Redis e RabbitMQ reais via Testcontainers, então o Docker precisa estar rodando. Na Etapa 0 eles verificam:

- Flyway aplicando as migrations;
- `/actuator/health` com `db`, `redis` e `rabbit` em `UP`;
- cache gerenciado pelo Redis e exchanges declaradas no RabbitMQ;
- formato `ProblemDetail` para 400, 404, 409, 403 e 500 (sem vazar detalhes internos);
- 401 sem credenciais, rotas públicas e CORS (origem permitida e não permitida).

## Roadmap

| Etapa | Conteúdo | Status |
|---|---|---|
| 0 | Fundação | feita (aguardando seu `mvn test`) |
| 1 | Autenticação e usuários | pendente |
| 2 | Catálogo, imagens, busca e cache | pendente |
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
