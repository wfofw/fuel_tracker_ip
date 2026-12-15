from pydantic import BaseModel, ConfigDict, Field

class AuthInput(BaseModel):
    email: str = Field(min_length=5, max_length=255)
    password: str = Field(min_length=8, max_length=128)

class TokenOutput(BaseModel):
    access_token: str
    token_type: str = "bearer"

class TripCreate(BaseModel):
    distance_km: float = Field(gt=0)
    consumption: float = Field(gt=0)
    fuel_price: float = Field(gt=0)
    passengers: int = Field(ge=1, le=20)
    total_cost: float = Field(ge=0)
    created_at: int = Field(gt=0)

class TripOutput(TripCreate):
    id: int
    model_config = ConfigDict(from_attributes=True)

class ReceiptCreate(BaseModel):
    station: str = Field(default="", max_length=255)
    liters: float = Field(gt=0)
    price_per_liter: float = Field(gt=0)
    odometer: float = Field(ge=0)
    total_cost: float = Field(ge=0)
    created_at: int = Field(gt=0)

class ReceiptOutput(ReceiptCreate):
    id: int
    model_config = ConfigDict(from_attributes=True)
