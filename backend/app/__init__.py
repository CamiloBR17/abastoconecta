"""Inicialización del paquete principal de AbastoConecta."""

from pathlib import Path

from dotenv import load_dotenv


BASE_DIR = Path(__file__).resolve().parents[1]

load_dotenv(
    dotenv_path=BASE_DIR / ".env",
    override=False,
    interpolate=False,
)
