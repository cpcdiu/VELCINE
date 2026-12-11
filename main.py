from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from app.config.settings import settings
from app.middleware.auth import create_jwt
from app.routers import admin
from app.schemas.models import LoginRequest

app = FastAPI(title=settings.app_name, version="2.1.0")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])

@app.middleware("http")
async def enforce_referrer_policy(request: Request, call_next):
    response = await call_next(request)
    response.headers["Referrer-Policy"] = "strict-origin-when-cross-origin"
    return response

app.include_router(admin.router)

@app.get("/health", tags=["System"])
async def health():
    return {"service": "velcine-fastapi-gateway", "status": "ok", "demo_mode": settings.demo_mode}

@app.post("/api/v1/auth/login", tags=["Auth"])
async def login(req: LoginRequest):
    role = "ADMIN" if req.email.lower() == "admin@velcine.io" else "USER"
    return {"access_token": create_jwt(req.email, role=role), "token_type": "bearer", "role": role}
