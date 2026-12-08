# E-Commerce Full Stack — Arquitetura e Plano de Implementação

> Versão 1 · 05/12/2026 · aguardando aprovação

## 1. Análise dos requisitos

| Área | Requisitos-chave | Pontos críticos |
|---|---|---|
| Autenticação | Cadastro, login/logout, JWT com expiração, roles ADMIN/CUSTOMER, BCrypt, perfil | Logout real com JWT stateless exige revogação (Redis) |
| Catálogo | CRUD, busca nome/descrição, filtros categoria/preço, paginação/ordenação, estoque, imagens | Cache com invalidação correta; busca eficiente |
| Carrinho | Add/remover/alterar qtd, subtotal/total, persistência | Preço sempre recalculado no servidor |
| Pedidos | Checkout, histórico, status, cancelamento, estoque após confirmação | Concorrência no estoque; idempotência do checkout |
| Pagamentos | Simulado, extensível (Stripe/Mercado Pago), sem dados de cartão | Fluxo assíncrono; troca de provedor sem tocar no domínio |
| Admin | Dashboard, produtos/categorias, usuários, pedidos, faturamento | Consultas agregadas pesadas → cache curto |
| Mensageria | Pedido criado, pagamento aprovado/recusado, estoque, notificações; retry + DLQ; Outbox | Consistência banco ↔ broker; consumidores idempotentes |
| Infra | Docker Compose local; AWS (RDS, ElastiCache, Amazon MQ, S3, ECS Fargate, IAM) | Perfis dev/prod; segredos fora do código |

## 2. Versões (verificadas em 05/12/2026)

| Tecnologia | Versão | Observação |
|---|---|---|
| Java | 21 (LTS) | JDK 21.0.13 no ambiente |
| Spring Boot | **4.1.2** (estável mais recente) | 4.2 ainda em RC; 3.5.x saiu do suporte OSS em jun/2026 |
| Spring Security | gerenciado pelo Boot (7.x) | |
| Testcontainers | 2.x (gerenciado pelo Boot) | Módulos renomeados: `testcontainers-postgresql` etc. |
| Flyway | gerenciado pelo Boot + `flyway-database-postgresql` | |
| springdoc-openapi | linha 3.x (compatível com Boot 4) | versão exata fixada no scaffold |
| MapStruct | 1.6.x | |
| AWS SDK for Java | v2 (BOM) | S3 |
| PostgreSQL / Redis / RabbitMQ | 17 / 7.4 / 4.x-management | imagens oficiais |
| React / Vite / React Router / Axios | 19 / 7 / 7 / 1.x | fixadas pelo `package-lock.json` no scaffold |

Decisões de dependência para reduzir risco:
- **JWT via `spring-boot-starter-oauth2-resource-server`** (Nimbus, mantido pelo Spring) em vez de biblioteca de terceiros. Assinatura HS256 com segredo vindo de variável de ambiente.
- **Sem Lombok**: DTOs como `record` Java; entidades com código explícito. Evita incompatibilidades com novas versões do compilador.
- **Logs estruturados nativos do Spring Boot** (`logging.structured.format.console=ecs`), sem dependência extra.

## 3. Arquitetura

### 3.1 Estilo: monólito modular orientado a eventos

```
                    ┌─────────────────────────────┐
  React (Vite) ───► │  ALB / Nginx  (/api → back) │
                    └──────────────┬──────────────┘
                                   ▼
┌──────────────────────── Spring Boot (1 deployable) ────────────────────────┐
│  auth │ user │ catalog │ cart │ order │ inventory │ payment │ notification │ admin │
│         └──── comunicação síncrona via Services (interfaces) ────┘           │
│  outbox relay ──publica──►  RabbitMQ  ──consome──► listeners (payment, order,│
│                                                     notification, inventory) │
└───────┬──────────────────────┬──────────────────────┬────────────────────────┘
   PostgreSQL               Redis                   S3 / disco local
 (dados + outbox)   (cache, refresh tokens,        (imagens)
                     denylist de JWT)
```

**Por quê:** um único deployable mantém o projeto executável e testável a cada etapa, mas os módulos se comunicam por eventos reais via RabbitMQ (publicação pelo Outbox, consumo por listeners com DLQ). Cada pacote de módulo é autocontido (controller/service/repository/entity/dto/mapper), então extrair `payment` ou `notification` para um serviço próprio depois exige mover o pacote, não reescrever. Microsserviços desde o início multiplicariam bancos, deploys e contratos sem ganho real para o portfólio — e criariam mais pontos de falha para demonstrar.

### 3.2 Camadas por módulo (package-by-feature + camadas)

```
com.portfolio.ecommerce
├── common/            # exceptions, ControllerAdvice, paginação, auditoria, utilidades
├── config/            # Redis, RabbitMQ, OpenAPI, CORS, Jackson, Clock
├── security/          # SecurityFilterChain, JwtService, TokenRevocationService
├── auth/              # controller, service, dto
├── user/              # entity, repository, service, controller, dto, mapper
├── catalog/           # category + product + images (+ storage/)
├── cart/
├── order/             # order, items, status history, state machine
├── inventory/         # reservas, movimentações, listeners de estoque
├── payment/           # PaymentGateway (porta), SimulatedPaymentGateway, listeners
├── notification/      # listeners + envio de e-mail
├── admin/             # dashboard/indicadores
└── messaging/         # outbox (entity, relay), topologia, eventos, idempotência
```

Regras: controllers só validam/convertem e delegam; toda regra fica em services; services expõem interfaces quando há mais de uma implementação (pagamento, storage); `@Transactional` nos services; entidades nunca saem pela API (sempre DTO via MapStruct).

### 3.3 Design patterns aplicados

| Pattern | Onde |
|---|---|
| Strategy / Ports & Adapters | `PaymentGateway` (Simulated, futuro Stripe/MercadoPago); `ImageStorage` (Local, S3) |
| State | Transições de `OrderStatus` validadas em um único lugar |
| Transactional Outbox | Eventos gravados na mesma transação do agregado |
| Idempotent Consumer | Tabela `processed_messages` por consumidor |
| Specification | Filtros dinâmicos do catálogo (JPA Specifications) |
| Factory | Seleção do gateway de pagamento por propriedade |

## 4. Modelo de dados (PostgreSQL, Flyway)

```
users (id uuid PK, name, email UNIQUE, password_hash, role, enabled, created_at, updated_at)
addresses (id, user_id FK, label, street, number, complement, district, city, state, zip_code, is_default)

categories (id, name UNIQUE, slug UNIQUE, description, active)
products (id, sku UNIQUE, name, slug UNIQUE, description, price NUMERIC(12,2),
          stock_on_hand INT, stock_reserved INT, category_id FK, active, featured,
          version BIGINT, created_at, updated_at,
          CHECK (stock_reserved >= 0 AND stock_reserved <= stock_on_hand))
product_images (id, product_id FK, storage_key, url, alt_text, position)
  └ índices GIN pg_trgm em name/description para busca

carts (id, user_id UNIQUE FK, updated_at)
cart_items (id, cart_id FK, product_id FK, quantity, UNIQUE(cart_id, product_id))

orders (id, order_number UNIQUE, user_id FK, status, subtotal, shipping_cost, total,
        ship_* (snapshot do endereço), idempotency_key, created_at, updated_at,
        UNIQUE(user_id, idempotency_key))
order_items (id, order_id FK, product_id FK, product_name, unit_price, quantity, line_total)
order_status_history (id, order_id FK, from_status, to_status, reason, changed_at)

payments (id, order_id FK, provider, provider_reference, status, amount, failure_reason, created_at)
stock_movements (id, product_id FK, order_id, type [RESERVE|RELEASE|COMMIT|ADJUST], quantity, created_at)

outbox_events (id uuid, aggregate_type, aggregate_id, event_type, routing_key, payload JSONB,
               status [PENDING|PUBLISHED|FAILED], attempts, created_at, published_at)
processed_messages (message_id, consumer, processed_at, PK(message_id, consumer))
```

Snapshots: o pedido copia nome, preço e endereço no momento da compra, para que edições futuras não alterem o histórico. Dados de cartão nunca chegam ao backend.

## 5. Fluxos de negócio principais

### 5.1 Estoque sem venda acima do disponível
Disponível = `stock_on_hand - stock_reserved`.
1. **Checkout** reserva com UPDATE atômico condicional:
   `UPDATE products SET stock_reserved = stock_reserved + :q WHERE id = :id AND stock_on_hand - stock_reserved >= :q` — 0 linhas afetadas ⇒ `InsufficientStockException`, rollback de todo o pedido. Itens são processados em ordem de `product_id` para evitar deadlock.
2. **Pagamento aprovado** ⇒ baixa definitiva (`on_hand -= q`, `reserved -= q`) — atende "atualizar estoque após confirmação".
3. **Recusa, cancelamento ou expiração** (job a cada minuto para pedidos `PENDING_PAYMENT` > 30 min) ⇒ libera a reserva.
4. Edição administrativa usa `@Version` (lock otimista). Toda variação vai para `stock_movements`.
5. Teste de concorrência com Testcontainers: N threads disputando as últimas unidades ⇒ exatamente o estoque disponível é vendido.

### 5.2 Ciclo do pedido
```
PENDING_PAYMENT ──pagamento aprovado──► PAID ──admin──► SHIPPED ──admin──► DELIVERED
      │                                   │
      ├─pagamento recusado─► PAYMENT_FAILED (reserva liberada)
      └─cancelado/expirado─► CANCELLED ◄──cancelado (estorno simulado)──┘
```
Cliente pode cancelar em `PENDING_PAYMENT` ou `PAID` (antes de enviar). Admin pode cancelar até `SHIPPED`. Transições inválidas ⇒ HTTP 409.

### 5.3 Checkout → pagamento (assíncrono)
1. `POST /api/orders` (header `Idempotency-Key`): lê carrinho, recalcula preços no servidor, reserva estoque, cria pedido, limpa carrinho, grava `order.created` no outbox — **uma transação**.
2. Outbox relay publica no RabbitMQ.
3. Listener de pagamento chama `PaymentGateway`, grava `payments`, grava `payment.approved` ou `payment.declined` no outbox.
4. Listener de pedido muda status e confirma/libera estoque, gravando `stock.updated` e `notification.requested`.
5. Listener de notificação envia e-mail. O frontend acompanha por polling do status do pedido.

Pagamento simulado: o frontend envia apenas um token de teste (ex.: `sim_approve`, `sim_decline`, `sim_error`). `sim_error` simula falha transitória do gateway para demonstrar retry e DLQ.

## 6. Redis

| Uso | Chave / cache | TTL | Invalidação |
|---|---|---|---|
| Produto por id/slug | `products::{id}` | 30 min | `@CacheEvict` em update/delete/imagem; evict por evento `stock.updated` |
| Listagem de destaques (home) | `featured-products` | 10 min | evict em qualquer escrita de produto |
| Categorias | `categories` | 6 h | evict em escrita de categoria |
| Indicadores do dashboard | `dashboard::{periodo}` | 5 min | expiração natural |
| Refresh tokens | `auth:refresh:{hash}` | 7 dias | removido no logout/rotação |
| Denylist de access token (logout) | `auth:revoked:{jti}` | tempo restante do token | expiração natural |

Decisões: cache-aside via Spring Cache (`RedisCacheManager` com TTL por cache, serialização JSON); **listagens paginadas com filtros não são cacheadas** (combinações demais, invalidação imprecisa — o índice trigram resolve a performance); o estoque exibido no detalhe vem do cache, mas a checagem real no checkout é sempre no banco. Sessões HTTP não são usadas (API stateless); o "gerenciamento de sessão" em Redis é a camada de refresh token + revogação.

## 7. RabbitMQ

```
Exchange: ecommerce.events (topic, durable)          DLX: ecommerce.dlx (direct)

routing key            fila                                 consumidor
order.created       →  payment.order-created.q           →  PaymentProcessor
payment.approved    ┐
payment.declined    ┴► order.payment-result.q             →  OrderPaymentListener
stock.updated       →  catalog.cache-eviction.q           →  ProductCacheEvictionListener
notification.*      →  notification.email.q               →  EmailNotificationListener
order.cancelled     →  notification.email.q (binding extra)

cada fila X tem x-dead-letter-exchange=ecommerce.dlx → X.dlq
```

- **Retry:** listener com retry stateless (3 tentativas, backoff exponencial 1s→2s→4s); esgotado ⇒ rejeita sem requeue ⇒ DLQ. Exceções de negócio não-recuperáveis vão direto para a DLQ.
- **Publicação confiável:** publisher confirms + mandatory; relay `@Scheduled` lê `outbox_events` com `FOR UPDATE SKIP LOCKED` (seguro com várias instâncias no ECS), marca `PUBLISHED` apenas após o ack.
- **Entrega at-least-once ⇒ consumidores idempotentes** via `processed_messages` (mesma transação do efeito).
- **Notificações reais:** Spring Mail + **Mailpit** no Docker Compose (caixa de entrada web em `localhost:8025`); em produção, SMTP do Amazon SES.

## 8. Segurança

- Access token JWT 15 min (claims: `sub`, `role`, `jti`) + refresh token opaco 7 dias com rotação, guardado em Redis como hash.
- Logout revoga refresh e coloca o `jti` na denylist.
- BCrypt (strength 12). Rate limit simples no login (Redis, por IP+e-mail).
- `@PreAuthorize` + regras de rota; donos só acessam seus pedidos/carrinho (checagem no service, 404 em vez de 403 para não vazar existência).
- CORS por lista de origens vinda de variável de ambiente. Respostas de erro no formato `ProblemDetail` (RFC 9457), sem stack trace.
- Actuator: só `health`/`info` públicos; demais exigem ADMIN.
- Segredos: `.env` local (no `.gitignore`, com `.env.example`), AWS Secrets Manager em produção. Primeiro admin criado a partir de variáveis de ambiente.
- Upload de imagem: validação de MIME real, extensão, tamanho máximo, nome gerado pelo servidor.

## 9. Frontend

```
frontend/src
├── api/            # axios instance, interceptors (token, refresh automático), módulos por recurso
├── context/        # AuthContext, CartContext
├── routes/         # AppRoutes, ProtectedRoute, AdminRoute
├── components/     # ui/ (Button, Input, Modal, Pagination, Spinner…), layout/, product/, cart/
├── pages/          # Home, Catalog, ProductDetail, Login, Register, Cart, Checkout,
│                   # Orders, OrderDetail, Profile, admin/{Dashboard, Products, Categories, Users, Orders}
├── hooks/          # useDebounce, useQueryParams…
├── styles/         # tokens CSS (cores, tipografia, espaçamento), globals
└── utils/          # formatação BRL, datas
```
Filtros do catálogo refletidos na URL (compartilháveis). Visual de loja (vitrine, cards com imagem, mini-carrinho), não de painel. Em produção, build estático servido por Nginx.

## 10. Testes

| Tipo | Ferramentas | Foco |
|---|---|---|
| Unitários | JUnit 5, Mockito, AssertJ | regras de pedido, máquina de estados, cálculo do carrinho, gateway simulado |
| Slice | `@WebMvcTest`, `@DataJpaTest` | validação, segurança das rotas, queries |
| Integração | `@SpringBootTest` + Testcontainers (Postgres, Redis, RabbitMQ) | auth ponta a ponta, checkout → pagamento → estoque via broker, cache, DLQ |
| Concorrência | Testcontainers + `ExecutorService` | sem overselling |

## 11. Docker e AWS

- **Local:** `docker-compose.yml` com postgres, redis, rabbitmq (management), mailpit, backend, frontend (Nginx). Dockerfiles multi-stage, usuário não-root, healthchecks.
- **Perfis:** `application.yml` (comum), `-dev.yml`, `-prod.yml`, `-test.yml`.
- **AWS (Terraform, sem `apply` sem sua autorização):** VPC com subnets públicas/privadas, ALB, ECR, ECS Fargate (backend e frontend), RDS PostgreSQL, ElastiCache Redis (TLS), Amazon MQ for RabbitMQ (AMQPS 5671), S3 para imagens (acesso via task role, URLs públicas via CloudFront opcional), Secrets Manager, IAM com menor privilégio, CloudWatch Logs. Guia `docs/DEPLOY-AWS.md`.

## 12. Plano de implementação

Cada etapa termina com o código compilando, testes passando e o resumo (o que foi feito, arquivos, como rodar, o que falta). Frontend entra junto com cada funcionalidade de backend para não haver tela sem integração.

| # | Etapa | Entregáveis |
|---|---|---|
| 0 | Fundação | Monorepo, `pom.xml`, perfis, Flyway baseline, compose de infraestrutura, Actuator, logs ECS, `ProblemDetail` global, OpenAPI, base de testes Testcontainers, scaffold Vite |
| 1 | Autenticação e usuários | Cadastro, login, refresh, logout, roles, perfil, endereços, seed de admin; telas Login/Cadastro/Perfil, rotas protegidas |
| 2 | Catálogo | Categorias, produtos, imagens (local/S3), busca trigram, filtros, paginação, cache Redis; telas Home, Catálogo, Detalhe |
| 3 | Carrinho | API + persistência + recálculo; tela Carrinho e mini-carrinho |
| 4 | Pedidos e estoque | Checkout idempotente, reservas, histórico, cancelamento, expiração, outbox + topologia RabbitMQ; telas Checkout, Pedidos |
| 5 | Pagamentos e notificações | Gateway simulado assíncrono, retries, DLQ, e-mails via Mailpit, teste de fluxo completo |
| 6 | Administração | Gestão de produtos/categorias/usuários/pedidos, dashboard de vendas; telas admin |
| 7 | Docker e AWS | Dockerfiles, compose completo, Terraform, guia de deploy |
| 8 | Documentação e revisão | README profissional, exemplos de requisições, revisão final |
