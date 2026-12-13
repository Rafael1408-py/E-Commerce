# E-Commerce Full Stack

Projeto de portfólio: loja virtual com backend Java/Spring Boot e frontend React, usando PostgreSQL, Redis e RabbitMQ.

> **Status:** Etapa 6 (Painel administrativo) concluída. Veja o plano completo em `docs/PLANO-ARQUITETURA.md`.

## Tecnologias

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Web MVC, Data JPA, Security (JWT/OAuth2 Resource Server), Validation, Actuator, Flyway, Spring Mail |
| Dados | PostgreSQL 17 (pg_trgm para busca), Redis 7.4 (cache), RabbitMQ 4 (mensageria) |
| Frontend | React, Vite, React Router, Axios, CSS |
| Documentação da API | springdoc-openapi (Swagger UI) |
| Testes | JUnit 5, Mockito, Spring Boot Test, Testcontainers |
| Infraestrutura | Docker, Docker Compose, Mailpit (SMTP local; AWS prevista para a Etapa 7) |

## Estrutura de pastas

```
ecommerce/
├── backend/                 API Spring Boot (Maven)
│   └── src/main/java/com/portfolio/ecommerce
│       ├── catalog              categorias, produtos, filtros, imagens e cache do catálogo
│       ├── cart                 carrinho persistente, itens e recálculo de preços
│       ├── order                checkout idempotente, ciclo de vida, consulta e cancelamento
│       ├── inventory            reserva/liberação atômica e movimentações de estoque
│       ├── payment              gateway simulado, cobranças e eventos de resultado
│       ├── notification         composição e envio dos e-mails transacionais
│       ├── admin                dashboard de vendas, gestão de usuários e pedidos
│       ├── messaging            exchanges, filas, DLQs, consumidores idempotentes e relay do outbox
│       ├── common               exceções (ProblemDetail), paginação e utilitários
│       ├── config               CORS, cache Redis, storage de imagens, OpenAPI, relógio
│       ├── auth                 cadastro, login, refresh, logout
│       ├── user                 usuários, endereços e perfil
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
   Abra http://localhost:5173. A home lista os destaques, o catálogo fica em `/catalogo` e cada produto em `/produtos/{slug}`. Crie uma conta em `/cadastro` ou entre em `/login`; o perfil fica em `/perfil`, o carrinho em `/carrinho`, o checkout em `/checkout` e os pedidos em `/pedidos`. Usuários com papel `ADMIN` veem o link **Admin**, que abre o painel em `/admin`.

Serviços auxiliares: console do RabbitMQ em http://localhost:15672 e caixa de e-mails (Mailpit) em http://localhost:8025.

Para exercitar o fluxo de pagamento, finalize um pedido escolhendo um dos cartões de teste no checkout. O detalhe do pedido em `/pedidos/{id}` atualiza o status automaticamente enquanto a cobrança está pendente, e os e-mails aparecem no Mailpit.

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
| `ORDER_EXPIRATION_MINUTES` | tempo até um pedido `PENDING_PAYMENT` expirar e liberar o estoque | `30` |
| `ORDER_EXPIRATION_INTERVAL_MS` / `ORDER_EXPIRATION_INITIAL_DELAY_MS` | intervalo e atraso inicial do job de expiração | `60000` |
| `OUTBOX_RELAY_INTERVAL_MS` / `OUTBOX_RELAY_INITIAL_DELAY_MS` | intervalo e atraso inicial do relay do outbox | `2000` / `5000` |
| `OUTBOX_MAX_ATTEMPTS` / `OUTBOX_CONFIRM_TIMEOUT_MS` | tentativas antes de marcar `FAILED` e timeout do publisher confirm | `5` / `5000` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` | SMTP e remetente dos e-mails transacionais | `localhost:1025` / `no-reply@ecommerce.local` (Mailpit) |
| `NOTIFICATIONS_ENABLED` | liga/desliga o envio de e-mails sem afetar o restante do fluxo | `true` |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | credenciais SMTP (Amazon SES) | **obrigatórias no perfil `prod`** |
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
- upload de imagem validado pelo conteúdo real (JPEG/PNG/GIF), armazenado e removido do disco;
- carrinho: persistência por usuário, isolamento entre contas, recálculo de preço/estoque, limites e remoção ao excluir o produto;
- pedidos: checkout idempotente, reserva de estoque, concorrência sem overselling, isolamento entre contas, cancelamento, expiração, ajustes de estoque e publicação do `order.created` no RabbitMQ;
- pagamentos: aprovação, recusa e falha transitória com rollback, baixa/liberação de estoque, eventos publicados e idempotência dos consumidores (reentrega não duplica efeitos);
- painel administrativo: dashboard com receita, ticket médio, séries e cache, busca de usuários com alteração de papel/status e proteção contra auto-bloqueio, e listagem/filtros de pedidos com cancelamento e transições de envio/entrega;
- máquina de estados do pedido (transições válidas e terminais).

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

Administração do catálogo (requer `ROLE_ADMIN`):

| Método | Rota | Descrição |
|---|---|---|
| GET / POST | `/api/admin/categories` | Lista todas / cria categoria |
| GET / PUT / DELETE | `/api/admin/categories/{id}` | Detalhe / atualiza / exclui categoria |
| GET / POST | `/api/admin/products` | Lista com filtros administrativos / cria produto |
| GET / PUT / DELETE | `/api/admin/products/{id}` | Detalhe / atualiza / exclui produto |
| POST | `/api/admin/products/{id}/images` | Envia imagem (`multipart/form-data`: `file`, `altText`) |
| DELETE | `/api/admin/products/{id}/images/{imageId}` | Remove imagem e apaga o arquivo |

As imagens aceitas são JPEG, PNG e GIF (tipo detectado pelos bytes, não pelo `Content-Type`), com limite de 5 MB. O armazenamento local fica em `STORAGE_LOCAL_DIR` e é servido em `/uploads/**`; a porta `ImageStorage` permite trocar por S3 sem alterar os serviços.

Painel administrativo (requer `ROLE_ADMIN`):

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/admin/dashboard` | Indicadores do período (`days`, padrão 30): receita, pedidos, ticket médio, por status, por dia, top produtos e pedidos recentes |
| GET | `/api/admin/users` | Lista paginada; aceita `q`, `role`, `enabled`, `page` e `size` |
| GET | `/api/admin/users/{id}` | Detalhe do usuário |
| PATCH | `/api/admin/users/{id}` | Altera `role` e/ou `enabled` |
| GET | `/api/admin/orders` | Lista paginada de todos os pedidos; aceita `status`, `q` (número/cliente/e-mail), `from`, `to`, `page` e `size` |
| GET | `/api/admin/orders/{id}` | Detalhe com cliente, itens, endereço e histórico |
| PATCH | `/api/admin/orders/{id}/status` | Altera o status (`SHIPPED`, `DELIVERED` ou `CANCELLED`) com `reason` opcional |

A receita do dashboard considera pedidos `PAID`, `SHIPPED` e `DELIVERED`, agrupados por dia em UTC, e o resultado fica em cache por 5 min por período. Um administrador não pode remover o próprio papel `ADMIN` nem desativar a própria conta. As transições administrativas usam a mesma máquina de estados do checkout: `PAID → SHIPPED → DELIVERED`; cancelar continua permitido apenas em `PENDING_PAYMENT` ou `PAID` e libera o estoque conforme a regra do pedido.

Carrinho (requer `Authorization: Bearer <accessToken>`):

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/cart` | Carrinho atual (vazio se o usuário ainda não adicionou itens) |
| POST | `/api/cart/items` | Adiciona `{ productId, quantity }`; se o produto já estiver no carrinho, incrementa a quantidade |
| PUT | `/api/cart/items/{itemId}` | Define a quantidade exata do item |
| DELETE | `/api/cart/items/{itemId}` | Remove um item |
| DELETE | `/api/cart` | Limpa o carrinho |

O carrinho é persistido em `carts`/`cart_items` e guarda apenas produto e quantidade. Preço unitário, total da linha, subtotal e total são **sempre recalculados no servidor** a partir do produto atual. O item também informa `availableStock`, `active` e `available`; se o preço ou o estoque mudarem, a próxima leitura já reflete o novo estado. Adicionar ao carrinho não reserva estoque: a validação definitiva acontece no checkout.

Pedidos (requer `Authorization: Bearer <accessToken>`):

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/orders` | Checkout; exige o header `Idempotency-Key` e o corpo `{ "addressId": "...", "paymentToken": "sim_approve" }` |
| GET | `/api/orders` | Histórico paginado do usuário (`page`, `size` até 50) |
| GET | `/api/orders/{id}` | Detalhe com itens, endereço snapshot e histórico de status |
| POST | `/api/orders/{id}/cancel` | Cancela pedidos `PENDING_PAYMENT` ou `PAID` e libera o estoque |

O checkout recria os preços e confere o estoque no banco, grava o pedido, os itens, o snapshot do endereço, o histórico inicial e os eventos na mesma transação, e só então esvazia o carrinho. A reserva usa `UPDATE` condicional (`stock_on_hand - stock_reserved >= quantidade`), então checkouts concorrentes não vendem além do disponível. O valor de frete é `0.00` (frete grátis) e o total é sempre `subtotal + frete`.

O `paymentToken` é do gateway simulado e aceita `sim_approve`, `sim_decline` ou `sim_error`. Nenhum dado de cartão é solicitado ou armazenado. O checkout apenas cria o pedido `PENDING_PAYMENT` e grava `order.created`; a cobrança é processada de forma assíncrona, então a resposta do checkout não depende da disponibilidade do provedor.

A mesma `Idempotency-Key` do usuário devolve o pedido já criado (`200` em vez de `201`) sem reservar estoque novamente; a chave é normalizada (trim, máx. 100 caracteres) e protegida por advisory lock transacional. Cancelamento e expiração usam lock pessimista na linha do pedido para não liberar o estoque duas vezes. Pedidos `PENDING_PAYMENT` expiram após `ORDER_EXPIRATION_MINUTES` e são cancelados pelo job agendado.

Eventos: o outbox (`outbox_events`) é gravado na transação do agregado e publicado no exchange `ecommerce.events` pelo relay, que usa publisher confirms e marca `PUBLISHED` apenas após o ack. O fluxo da Etapa 5 é:

- `order.created` → `payment.order-created.q` → o processador chama o gateway e grava `payment.approved` ou `payment.declined`;
- `payment.approved`/`payment.declined` → `order.payment-result.q` → o pedido vira `PAID` (baixa definitiva do estoque) ou `PAYMENT_FAILED` (reserva liberada);
- `stock.updated` → `catalog.cache-eviction.q` → invalida o cache de produto e destaques;
- `notification.requested` e `order.cancelled` → `notification.email.q` → e-mail transacional enviado pelo Mailpit.

Cada fila tem uma DLQ (`*.q.dlq`). Os listeners usam retry com três tentativas (1s, 2s e 4s) e a tabela `processed_messages` (PK `message_id + consumer`) para idempotência. Falhas transitórias (`sim_error`) fazem rollback e reentrega; esgotadas as tentativas, a mensagem vai para a DLQ. O gateway é uma porta (`PaymentGateway`) com a implementação `SimulatedPaymentGateway`; trocar por Stripe/Mercado Pago significa fornecer outra implementação, sem alterar o domínio do pedido.

Estoque: `stock_movements` registra `RESERVE`, `RELEASE`, `COMMIT` e `ADJUST`. Pagamento aprovado gera `COMMIT` (saída do físico e da reserva); recusa, expiração e cancelamento antes do pagamento geram `RELEASE`; cancelamento de pedido pago gera `ADJUST` para devolver as unidades ao estoque físico. As edições administrativas de produto também geram `ADJUST` (estoque inicial na criação e delta nas atualizações), e um produto com estoque reservado não pode ser excluído.

### Cache (Redis)

| Chave | Conteúdo | TTL |
|---|---|---|
| `ecommerce::categories::active` | categorias ativas | 6 h |
| `ecommerce::featured-products::home` | destaques da home | 10 min |
| `ecommerce::products::{slug}` | detalhe do produto | 30 min |
| `ecommerce::dashboard::{days}` | indicadores do painel por período | 5 min |

Criações, atualizações e exclusões administrativas invalidam os caches afetados. Listagens paginadas com filtros não são cacheadas: o índice trigram resolve a consulta.

## Telas (frontend)

| Rota | Tela | Acesso |
|---|---|---|
| `/` | Home: destaques e navegação por categoria | público |
| `/catalogo` | Catálogo: busca, categorias, preço, ordenação e paginação | público |
| `/produtos/:slug` | Detalhe do produto, galeria de imagens e estoque | público |
| `/carrinho` | Carrinho: itens, quantidades, remoção e totais | autenticado |
| `/checkout` | Checkout: endereço, pagamento simulado, revisão dos itens e finalização | autenticado |
| `/pedidos` | Histórico paginado de pedidos com status | autenticado |
| `/pedidos/:id` | Detalhe do pedido, histórico, status do pagamento e cancelamento | autenticado |
| `/status` | Estado real do backend (`/actuator/health`) | público |
| `/login` | Login | público |
| `/cadastro` | Cadastro | público |
| `/perfil` | Perfil: dados, senha e endereços | autenticado |
| `/admin` | Dashboard: KPIs, receita por dia, status, top produtos e pedidos recentes | admin |
| `/admin/pedidos` | Pedidos de todos os clientes: filtros, detalhe, envio, entrega e cancelamento | admin |
| `/admin/produtos` | CRUD de produtos, estoque, imagens e destaque | admin |
| `/admin/categorias` | CRUD de categorias | admin |
| `/admin/usuarios` | Busca de usuários, promoção a admin e bloqueio/reativação | admin |

O `AuthContext` mantém a sessão em memória e o `axios` renova o access token automaticamente ao receber 401. O `CartContext` carrega o carrinho do usuário e mantém o contador do mini-carrinho sincronizado. O checkout gera uma `Idempotency-Key` por tentativa, reutilizada em reenvios, e envia o token do cartão de teste escolhido; após o sucesso, o carrinho é atualizado e o usuário vai para o detalhe do pedido. O detalhe consulta o status a cada 4 s enquanto o pedido está `PENDING_PAYMENT`, mostrando automaticamente a aprovação ou a recusa. Rotas privadas usam `ProtectedRoute`; o painel usa `AdminRoute` e um layout com abas, exibido apenas para `ROLE_ADMIN`.

## Roadmap

| Etapa | Conteúdo | Status |
|---|---|---|
| 0 | Fundação | concluída |
| 1 | Autenticação e usuários | concluída |
| 2 | Catálogo, imagens, busca e cache | concluída |
| 3 | Carrinho | concluída |
| 4 | Pedidos, estoque, Outbox e RabbitMQ | concluída |
| 5 | Pagamentos simulados e notificações | concluída |
| 6 | Painel administrativo | concluída |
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
