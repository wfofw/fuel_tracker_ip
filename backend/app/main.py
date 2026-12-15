from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
import jwt
from sqlalchemy.orm import Session

from . import models, schemas
from .database import Base, engine, get_db
from .security import ALGORITHM, SECRET_KEY, create_access_token, hash_password, verify_password

@asynccontextmanager
async def lifespan(_app: FastAPI):
    Base.metadata.create_all(bind=engine)
    yield

app = FastAPI(
    title="Fuel Tracker API",
    version="1.0.0",
    description="REST API приложения учёта расхода топлива",
    lifespan=lifespan,
)
bearer = HTTPBearer(auto_error=False)

@app.get("/health")
def health():
    return {"status": "ok", "service": "fuel-tracker-api"}

@app.post("/auth/register", response_model=schemas.TokenOutput, status_code=status.HTTP_201_CREATED)
def register(data: schemas.AuthInput, db: Session = Depends(get_db)):
    email = data.email.strip().lower()
    if "@" not in email or "." not in email.split("@")[-1]:
        raise HTTPException(status_code=400, detail="Некорректный адрес электронной почты")
    if db.query(models.User).filter(models.User.email == email).first():
        raise HTTPException(status_code=409, detail="Пользователь с таким email уже существует")
    user = models.User(email=email, password_hash=hash_password(data.password))
    db.add(user)
    db.commit()
    db.refresh(user)
    return {"access_token": create_access_token(user.id)}

@app.post("/auth/login", response_model=schemas.TokenOutput)
def login(data: schemas.AuthInput, db: Session = Depends(get_db)):
    email = data.email.strip().lower()
    user = db.query(models.User).filter(models.User.email == email).first()
    if not user or not verify_password(data.password, user.password_hash):
        raise HTTPException(status_code=401, detail="Неверный email или пароль")
    return {"access_token": create_access_token(user.id)}

def get_current_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
    db: Session = Depends(get_db),
):
    if credentials is None:
        raise HTTPException(status_code=401, detail="Требуется авторизация")
    try:
        payload = jwt.decode(credentials.credentials, SECRET_KEY, algorithms=[ALGORITHM])
        user_id = int(payload.get("sub", "0"))
    except (jwt.InvalidTokenError, ValueError, TypeError):
        raise HTTPException(status_code=401, detail="Недействительный токен")
    user = db.get(models.User, user_id)
    if user is None:
        raise HTTPException(status_code=401, detail="Пользователь не найден")
    return user

@app.post("/trips", response_model=schemas.TripOutput, status_code=status.HTTP_201_CREATED)
def create_trip(data: schemas.TripCreate, db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    trip = models.Trip(**data.model_dump(), user_id=user.id)
    db.add(trip)
    db.commit()
    db.refresh(trip)
    return trip

@app.get("/trips", response_model=list[schemas.TripOutput])
def list_trips(db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    return db.query(models.Trip).filter(models.Trip.user_id == user.id).order_by(models.Trip.created_at.desc()).all()

@app.delete("/trips/{trip_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_trip(trip_id: int, db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    trip = db.query(models.Trip).filter(models.Trip.id == trip_id, models.Trip.user_id == user.id).first()
    if trip is None:
        raise HTTPException(status_code=404, detail="Поездка не найдена")
    db.delete(trip)
    db.commit()

@app.post("/receipts", response_model=schemas.ReceiptOutput, status_code=status.HTTP_201_CREATED)
def create_receipt(data: schemas.ReceiptCreate, db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    receipt = models.Receipt(**data.model_dump(), user_id=user.id)
    db.add(receipt)
    db.commit()
    db.refresh(receipt)
    return receipt

@app.get("/receipts", response_model=list[schemas.ReceiptOutput])
def list_receipts(db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    return db.query(models.Receipt).filter(models.Receipt.user_id == user.id).order_by(models.Receipt.created_at.desc()).all()

@app.delete("/receipts/{receipt_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_receipt(receipt_id: int, db: Session = Depends(get_db), user: models.User = Depends(get_current_user)):
    receipt = db.query(models.Receipt).filter(models.Receipt.id == receipt_id, models.Receipt.user_id == user.id).first()
    if receipt is None:
        raise HTTPException(status_code=404, detail="Заправка не найдена")
    db.delete(receipt)
    db.commit()
