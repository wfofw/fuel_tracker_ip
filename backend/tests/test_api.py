import os
os.environ["DATABASE_URL"] = "sqlite://"

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app.database import Base, get_db
from app.main import app

engine = create_engine("sqlite://", connect_args={"check_same_thread": False}, poolclass=StaticPool)
TestingSession = sessionmaker(bind=engine, autoflush=False, autocommit=False)

@pytest.fixture
def client():
    Base.metadata.create_all(bind=engine)
    def override_get_db():
        db = TestingSession()
        try:
            yield db
        finally:
            db.close()
    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as test_client:
        yield test_client
    app.dependency_overrides.clear()
    Base.metadata.drop_all(bind=engine)

def test_register_login_and_store_trip(client):
    register = client.post("/auth/register", json={"email": "driver@example.com", "password": "password123"})
    assert register.status_code == 201
    token = register.json()["access_token"]

    login = client.post("/auth/login", json={"email": "driver@example.com", "password": "password123"})
    assert login.status_code == 200

    trip = client.post("/trips", headers={"Authorization": f"Bearer {token}"}, json={
        "distance_km": 100, "consumption": 7.5, "fuel_price": 60,
        "passengers": 2, "total_cost": 450, "created_at": 1730000000000
    })
    assert trip.status_code == 201
    assert trip.json()["total_cost"] == 450

    listing = client.get("/trips", headers={"Authorization": f"Bearer {token}"})
    assert listing.status_code == 200
    assert len(listing.json()) == 1

def test_rejects_duplicate_registration(client):
    payload = {"email": "driver@example.com", "password": "password123"}
    assert client.post("/auth/register", json=payload).status_code == 201
    assert client.post("/auth/register", json=payload).status_code == 409


def test_receipt_requires_auth_and_can_be_listed(client):
    unauthorized = client.get("/receipts")
    assert unauthorized.status_code == 401

    auth = client.post("/auth/register", json={"email": "owner@example.com", "password": "password123"})
    token = auth.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    receipt = client.post("/receipts", headers=headers, json={
        "station": "Test station", "liters": 30, "price_per_liter": 1.7,
        "odometer": 15000, "total_cost": 51, "created_at": 1730000000000
    })
    assert receipt.status_code == 201
    assert receipt.json()["station"] == "Test station"

    listing = client.get("/receipts", headers=headers)
    assert listing.status_code == 200
    assert len(listing.json()) == 1
