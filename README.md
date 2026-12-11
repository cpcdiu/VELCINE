# VELCINE — Global Cinematic Entertainment Platform

**Beyond the Screen. Every Story. Every World.**

## Architecture
- **Frontend (`frontend/`)**: React 18, TypeScript, Vite, Tailwind CSS, Three.js / R3F, GSAP, Framer Motion, Lucide React, Official YouTube IFrame Player, RBAC Admin Studio.
- **API Gateway (`fastapi/`)**: Python FastAPI, Pydantic v2, JWT RBAC (`USER` / `ADMIN`), Rate Limiter, YouTube Video ID validator, TMDB Metadata Import router, Swagger/OpenAPI at `/docs`.
- **Core Business Service (`java-service/`)**: Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, Hibernate, Maven.
- **Database (`database/migrations/`)**: PostgreSQL 16 with all 20 relational tables (`users`, `roles`, `movies`, `series`, `seasons`, `episodes`, `genres`, `countries`, `languages`, `cast_members`, `movie_cast`, `directors`, `movie_genres`, `movie_countries`, `trailers`, `streaming_sources`, `watchlists`, `viewing_history`, `ratings`, `featured_content`).
- **Storage (`storage/`)**: Validated poster & backdrop uploads.
- Visit Live Site :  https://cpcdiu.github.io/VELCINE/
- If First one not work then visit : https://nahinur369-glitch.github.io/VELCINE/

## Quick Start
```bash
cp .env.example .env
docker compose up --build
```
