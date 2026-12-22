# Clinic Management System - Microservices Architecture

A comprehensive clinic management system built with **Spring Boot microservices architecture**, implementing **CQRS/Event Sourcing** patterns with **Axon Framework**, and featuring an **AI-powered chatbot** for patient assistance.

## 🎯 Project Overview

This project demonstrates a production-ready microservices application for managing clinic operations, including patient registration, appointment booking, medical package management, examination workflows, payment processing, and AI-assisted patient support.

**Target Position**: Java Developer  
**Tech Stack**: Java 21, Spring Boot 3.x, Axon Framework, PostgreSQL, Docker, Python (AI Service)

---

## 🏗️ System Architecture

### Microservices Overview

The system consists of **4 services and an API gateway**, one per bounded context, each with its own database (**Database-per-Service**):

| Service | Port | Responsibility | Database | Java package |
|---------|------|----------------|----------|--------------|
| **api-gateway** | 8080 | Single entry point, JWT verification at the edge, routing | - | `com.clinic.c46.gateway` |
| **organization-service** | 8081 | Authentication (JWT), email verification, staff, doctors, departments | organization_db | `com.clinic.c46.organization` |
| **booking-service** | 8086 | Patients, appointment booking (Saga), medical packages, payments (VNPay) | booking_db | `com.clinic.c46.booking` |
| **clinical-service** | 9093 | Medical forms, Redis queue, examination workflow, results | clinical_db | `com.clinic.c46.clinical` |
| **platform-service** | 8084 | Email notifications and file upload (AWS S3) | platform_db | `com.clinic.c46.platform` |
| **ai-service** (Python) | 8000 | AI chatbot with LangChain, RAG, and LangGraph | vector_db | - |

Shared code lives in libraries, not services: `platform-starter` (Axon, retry, cache, error handling, JWT verification as Spring Boot auto-configuration), `platform-archunit` (architecture rules, test scope only) and one `<context>-contract` per service (`organization-`, `booking-`, `clinical-`, `platform-contract`) holding the events, queries and DTOs that context publishes. A service may depend on another context only through its contract, never on its classes.

Contexts talk through **events** (one-way) and **queries** (read). Commands only target aggregates inside their own context; the two exceptions are the capability calls `SendOTPVerificationCommand` (mail) and `UploadCsvFileCommand` (file).

### Infrastructure Components

- **Axon Server** (8024): Event Store and Message Routing for CQRS/ES
- **PostgreSQL** (5432): PostgreSQL 15 with the pgvector extension for AI embeddings
- **Redis** (6379): Caching and queue management
- **Nginx**: Reverse proxy, TLS termination and rate limiting (production)

---

## 💡 Key Technical Highlights

### 1. **CQRS & Event Sourcing with Axon Framework**

Implemented **Command Query Responsibility Segregation** and **Event Sourcing** patterns using Axon Framework 4.11.2:

- **Command Side**: Aggregates handle business logic and emit domain events
- **Query Side**: Projections maintain read-optimized views
- **Event Store**: Axon Server stores all domain events for complete audit trail
- **Saga Pattern**: Orchestrates distributed transactions (e.g., `BookingProcessingSaga`)

### 2. **Hexagonal Architecture**

Every service uses the same layout, enforced by ArchUnit tests (`*ArchitectureTest`):

- `domain/`: aggregates, commands, events, value objects; no JPA, web or Axon gateways
- `application/`: use-case ports (`port/in`, `port/out`), services, sagas, schedulers
- `infrastructure/adapter/`: split by technology (JPA, Redis, REST, WebSocket, Axon handlers, external contexts, payment)

Stored events use stable type strings (`META-INF/c46/event-types.properties`) instead of class names, so event classes can be moved or renamed safely. Authorized reads go through application read services with method security and row-level visibility rules.

#### Sagas

| Saga | Service | Coordinates |
|------|---------|-------------|
| `BookingProcessingSaga` | booking | Email verification, patient and appointment creation, slot release on failure |
| `EmailVerificationProcessingSaga` | organization | OTP email verification |
| `ClinicWorkFlowProcessingSaga` | clinical | Invoice, examination, service queue, payment for one medical form |
| `QueueItemProcessingSaga` | clinical | Lifecycle of one queue item |

Failure paths use retries, deadlines and compensating actions.

### 3. **AI-Powered Patient Assistant**

Built an intelligent chatbot using **Python FastAPI** with advanced AI technologies:

- **LangChain**: Framework for LLM application development
- **LangGraph**: State machine for conversation flow management
- **RAG (Retrieval Augmented Generation)**: 
  - Vector embeddings stored in PostgreSQL with pgvector
  - Semantic search for doctor information, medical packages, and FAQs
  - OpenAI embeddings (1536 dimensions)
- **Tool Calling**: Integration with clinic APIs for real-time data
- **Medical Symptom Analyzer**: Rule-based system for accurate medical package recommendations

**Key Features**:
- Appointment booking assistance
- Doctor and medical package recommendations
- Clinic information Q&A
- Symptom-based consultation

### 4. **API Gateway Pattern**

Spring Cloud Gateway is the single entry point:
- Routing under `/api/**`, including `/api/ai/**` to the AI service
- JWT verification at the edge, with a configurable list of public paths
- CORS configuration

Rate limiting is done by Nginx in production. In production Nginx also routes the examination WebSocket (`/ws/exam-workflow`) directly to clinical-service.

### 5. **Event-Driven Architecture**

Services integrate through events and queries over Axon Server:
- Loose coupling between bounded contexts
- Data used in lists and joins is replicated from events
- Event replay to rebuild read models

### 6. **Third-Party Integrations**

- **AWS S3**: File storage with CloudFront CDN
- **VNPay**: Payment gateway integration
- **Gmail SMTP**: Email notification service
- **OpenAI API**: GPT models for AI chatbot

---

## 🛠️ Technologies & Frameworks

### Backend (Java)
- **Spring Boot 3.5.7**: Core framework
- **Spring Data JPA**: Database access and ORM
- **Spring Web**: RESTful API development
- **Spring Actuator**: Health checks and monitoring
- **Spring Cloud Gateway 2025.0**: API gateway
- **JJWT**: First-party JWT issuing and verification
- **Quartz**: Persistent scheduled jobs
- **Flyway**: Versioned migrations where used
- **ArchUnit**: Architecture tests
- **Axon Framework 4.11.2**: CQRS/Event Sourcing
- **Lombok**: Boilerplate code reduction
- **SpringDoc OpenAPI**: API documentation (Swagger)
- **Spring Retry**: Automatic retry mechanisms

### AI Service (Python)
- **FastAPI**: High-performance web framework
- **LangChain**: LLM application framework
- **LangGraph**: Conversation state management
- **OpenAI API**: GPT-4 and embeddings
- **pgvector**: Vector similarity search
- **psycopg2**: PostgreSQL driver
- **APScheduler**: Periodic data sync

### Database & Storage
- **PostgreSQL 15**: Primary database with pgvector extension
- **Redis**: Caching and queue management
- **AWS S3**: Object storage
- **Axon Server**: Event store

### DevOps & Deployment
- **Docker & Docker Compose**: Containerization
- **Maven**: Build automation
- **Nginx**: Reverse proxy and SSL

---

## 📋 Core Features

### Patient Management
- Patient registration and profile management
- Medical history tracking
- Appointment booking with real-time slot availability

### Appointment System
- Shift-based scheduling (Morning, Afternoon)
- Booking without an account, confirmed by email verification
- Doctor availability management
- Automated booking confirmation via email
- Queue management with Redis

### Medical Package Management
- CRUD operations for medical packages and services
- Bulk import/export via CSV
- Pricing management
- Soft delete implementation

### Examination Workflow
- Queue-based patient flow
- Real-time status updates over WebSocket
- Examination record management
- Integration with payment service

### Payment Processing
- VNPay payment gateway integration and cash payment
- Payment status tracking
- Invoice generation
- Automated receipt emails

### AI Chatbot
- Natural language conversation
- Appointment booking assistance
- Medical package recommendations based on symptoms
- Doctor search and information retrieval

---

## 🧪 Testing

Tests use JUnit 5 and Mockito:

- **Aggregate and saga tests**: Axon `AggregateTestFixture` / `SagaTestFixture`
- **Unit tests**: Services, policies, retries and schedulers
- **Architecture tests**: ArchUnit rules on every service
- **Event contract tests**: Serializer, event catalog and aggregate type names

---

## 🚀 Getting Started

### Prerequisites
- Java 21
- Docker & Docker Compose (v2.24 or newer)
- Maven 3.8+
- An OpenAI API key (AI service only)

The frontend is not part of this repository.

### Running the Application

1. **Clone the repository**
```bash
git clone <repository-url>
cd BE
```

2. **Configure environment variables**
```bash
cp infrastructure/env/.env.example infrastructure/env/.env
# Edit infrastructure/env/.env with your configurations (AWS, OpenAI API keys, etc.)
```

3. **Start all services with Docker Compose (dev)**
```bash
docker compose --env-file infrastructure/env/.env \
  -f infrastructure/docker/docker-compose.yml -f infrastructure/docker/docker-compose.dev.yml up
```

Everything that is not code (compose files, database init scripts, nginx, env files, deploy scripts, demo assets) lives in [`infrastructure/`](infrastructure/README.md).

The dev override runs each service from the mounted source (`mvn spring-boot:run` in a Maven JDK image, with a shared `m2-cache` volume), publishes every port and opens a remote debug port per service (organization 5005, booking 5006, clinical 5007, platform 5008, gateway 5009). Spring DevTools restarts a service when its `target/classes` changes, so rebuild from the IDE.

4. **Access the services**
- API Gateway: http://localhost:8080
- organization 8081, booking 8086, clinical 9093, platform 8084
- Axon Server Dashboard: http://localhost:8024
- AI Service: http://localhost:8000
- Static demo pages: http://localhost:9999

### Building Individual Services

```bash
# Build everything (libraries first, in reactor order)
mvn clean install

# Build one service and the libraries it needs
mvn -pl booking-service -am package

# Run one test class
mvn -pl booking-service -Dtest=SlotAggregateTest test
```

On a machine with only JDK 25, add `-Dlombok.version=1.18.44 -Dmaven-compiler-plugin.version=3.13.0 -Dmaven.compiler.proc=full` to every Maven command.

Every `*ApplicationTests` (`contextLoads`) needs Postgres and Axon Server and fails outside Docker; that is expected. `FormIoHtmlRendererTest.testFileRendering` is a known failure.

### Production Deployment to AWS EC2

The project includes production-ready deployment configurations for AWS EC2 with SSL/TLS encryption:

**Deployment Files**:
- `infrastructure/docker/docker-compose.yml` + `docker-compose.prod.yml`: base stack plus the production override (nginx, TLS, tuned JVM/Postgres, secrets required from the environment)
- `infrastructure/deploy/deploy-ssl-guide.md`: SSL deployment guide
- `infrastructure/deploy/setup-ssl.sh`: SSL certificate management with Let's Encrypt
- `infrastructure/nginx/nginx.conf`: Nginx reverse proxy with SSL termination

**Key Production Features**:
- ✅ **SSL/TLS Encryption**: Let's Encrypt certificates with auto-renewal
- ✅ **Nginx Reverse Proxy**: SSL termination and rate limiting
- ✅ **Security Headers**: HSTS, CSP, X-Frame-Options
- ✅ **WebSocket Support**: Secure WSS connections for real-time features
- ✅ **Health Checks**: Automated service health monitoring
- ✅ **Resource Optimization**: Production-tuned JVM settings and database configurations

**Deployment Process**:
```bash
# 1. On the EC2 host: get the repository and create the env file
git clone <repository-url> && cd BE
cp infrastructure/env/.env.prod.example infrastructure/env/.env.prod   # then fill in the secrets

# 2. Setup SSL (first time only)
./infrastructure/deploy/setup-ssl.sh obtain

# 3. Deploy services
docker compose --env-file infrastructure/env/.env.prod \
  -f infrastructure/docker/docker-compose.yml -f infrastructure/docker/docker-compose.prod.yml up -d --build

# 4. Verify deployment
curl https://your-domain.com/actuator/health
```

**Production Environment**:
- **Domain**: clinic46.duckdns.org (example)
- **SSL Certificate**: Let's Encrypt (auto-renewal via cron)
- **Database**: PostgreSQL with production-optimized configurations
- **Monitoring**: Spring Boot Actuator health endpoints
- **Logging**: Centralized logging with volume mounts

---

## 📊 Database Schema

Each microservice maintains its own database schema:

- **Command Side**: Aggregate state and domain events (Axon tables)
- **Query Side**: Denormalized views optimized for reads
- **Soft Delete**: `deletedAt` timestamp on read models (`BaseView`)
- **Audit Fields**: `createdAt`, `updatedAt` on read models extending `BaseView`
- **Schema Management**: Hibernate `ddl-auto=update`, plus Flyway migrations where used

---

## 🔐 Security

- **JWT Authentication**: Token-based authentication issued by organization-service and verified at the gateway
- **Role-Based Access Control (RBAC)**: Roles `ADMIN`, `MANAGER`, `DOCTOR`, `RECEPTIONIST`, plus row-level read authorization
- **API Gateway Security**: Centralized authentication enforcement
- **Environment Variables**: Sensitive data stored in .env files
- **HTTPS**: SSL/TLS encryption in production (Nginx with Let's Encrypt)

---

## 📈 Scalability & Performance

- **Horizontal Scaling**: Each microservice can be scaled independently
- **Database Connection Pooling**: Optimized PostgreSQL configurations
- **Redis Caching**: Reduced database load for frequently accessed data
- **Event-Driven**: Asynchronous processing for non-blocking operations
- **CDN Integration**: CloudFront for static file delivery

---

## 🎓 Learning Outcomes & Skills Demonstrated

As a **Java Developer**, this project showcases my proficiency in:

### Core Java & Spring Boot
✅ RESTful API design and implementation  
✅ Spring Data JPA and database modeling  
✅ Dependency Injection and IoC container  
✅ Exception handling and validation  
✅ Logging and monitoring with Actuator  

### Advanced Architecture Patterns
✅ Microservices architecture design  
✅ CQRS and Event Sourcing with Axon Framework  
✅ Saga pattern for distributed transactions  
✅ Event-driven architecture  
✅ Domain-Driven Design (DDD) principles  

### Database & Persistence
✅ PostgreSQL database design and optimization  
✅ JPA/Hibernate ORM mapping  
✅ Database migration and versioning  
✅ Query optimization and indexing  

### DevOps & Deployment
✅ Docker containerization  
✅ Docker Compose orchestration  
✅ Environment configuration management  

### Integration & Communication
✅ Third-party API integration (AWS S3, VNPay, OpenAI)  
✅ Email service integration  
✅ Inter-service communication patterns  
✅ API Gateway implementation  

### Software Engineering Best Practices
✅ Clean Code principles  
✅ SOLID principles  
✅ Git version control  
✅ API documentation with OpenAPI/Swagger  
✅ Error handling and retry mechanisms  

---

## 📝 API Documentation

API documentation is available via Swagger UI for each service:

- booking-service: http://localhost:8086/swagger-ui.html
- organization-service: http://localhost:8081/swagger-ui.html
- clinical-service: http://localhost:9093/swagger-ui.html
- platform-service: http://localhost:8084/swagger-ui.html

---

## 🔄 Future Enhancements

The next goal is to move from a single EC2 host to a production-grade platform on **AWS ECS Fargate**. None of the items below is implemented yet.

- [ ] **Foundation**: Terraform, ECS Fargate, ALB with HTTPS, RDS, ElastiCache, EFS for Axon Server, GitHub Actions CI/CD with OIDC, CloudWatch, baseline benchmark
- [ ] **Production hardening**: DevSecOps pipeline, WAF, GuardDuty, Security Hub, OpenTelemetry/X-Ray tracing, SLOs and runbooks
- [ ] **Scalability**: auto scaling, removal of stateful bottlenecks, connection management, caching, load testing
- [ ] **High availability**: Multi-AZ, database and Redis failover, Axon Server HA strategy, failure testing
- [ ] **Release engineering**: blue/green and canary deployments, backward-compatible schema and event changes
- [ ] **Disaster recovery**: multi-region standby with measured RTO/RPO
- [ ] **Operations and FinOps**: multi-account setup, governance, cost control
- [ ] **Testing**: Testcontainers-based integration tests and higher coverage

---

## 👨‍💻 Developer Information

**Name**: HoangNgM  
**Position**: Junior Java Developer Candidate  
**Email**: hoangminhng208@gmail.com  
**GitHub**: [hoangngm2083](https://github.com/hoangngm2083)

---

## 📄 License

This project is developed for educational and portfolio purposes.

---

## 🙏 Acknowledgments

- **Axon Framework** for CQRS/ES implementation
- **Spring Boot** ecosystem for rapid development
- **LangChain** for AI integration capabilities
- **Docker** for containerization simplicity

---

