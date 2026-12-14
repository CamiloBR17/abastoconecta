"""Entidades del dominio. Todas las cantidades monetarias son DECIMAL, no float."""
from datetime import datetime, timezone
from decimal import Decimal
from sqlalchemy import CheckConstraint, ForeignKey, Numeric, String, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.database import Base

class Cliente(Base):
    __tablename__='clientes'
    id: Mapped[int] = mapped_column(primary_key=True)
    nombre: Mapped[str] = mapped_column(String(100))
    correo: Mapped[str] = mapped_column(String(120), unique=True, index=True)
    hash_contrasena: Mapped[str] = mapped_column(String(240))
    activo: Mapped[bool] = mapped_column(default=True)

class Categoria(Base):
    __tablename__='categorias'
    id: Mapped[int] = mapped_column(primary_key=True)
    nombre: Mapped[str] = mapped_column(String(100), unique=True)
    activa: Mapped[bool] = mapped_column(default=True)

class Producto(Base):
    __tablename__='productos'
    __table_args__=(CheckConstraint('stock >= 0',name='ck_stock_no_negativo'), CheckConstraint('precio >= 0',name='ck_precio_no_negativo'))
    id: Mapped[int] = mapped_column(primary_key=True)
    categoria_id: Mapped[int] = mapped_column(ForeignKey('categorias.id'))
    nombre: Mapped[str] = mapped_column(String(120))
    marca: Mapped[str] = mapped_column(String(100))
    imagen_url: Mapped[str] = mapped_column(String(250),default='')
    presentacion: Mapped[str] = mapped_column(String(80))
    precio: Mapped[Decimal] = mapped_column(Numeric(12,2))
    stock: Mapped[int] = mapped_column(default=0)
    activo: Mapped[bool] = mapped_column(default=True)

class Pedido(Base):
    __tablename__='pedidos'
    __table_args__=(UniqueConstraint('cliente_id','clave_idempotencia',name='uq_cliente_clave'),)
    id: Mapped[int] = mapped_column(primary_key=True)
    cliente_id: Mapped[int] = mapped_column(ForeignKey('clientes.id'))
    estado: Mapped[str] = mapped_column(String(30), default='CONFIRMADO')
    total: Mapped[Decimal] = mapped_column(Numeric(12,2),default=Decimal('0.00'))
    clave_idempotencia: Mapped[str] = mapped_column(String(100))
    huella_solicitud: Mapped[str] = mapped_column(String(64))
    fecha: Mapped[datetime] = mapped_column(default=lambda: datetime.now(timezone.utc))
    detalles: Mapped[list['DetallePedido']] = relationship(back_populates='pedido', cascade='all, delete-orphan')

class DetallePedido(Base):
    __tablename__='detalles_pedido'
    __table_args__=(CheckConstraint('cantidad > 0',name='ck_cantidad_positiva'),)
    id: Mapped[int] = mapped_column(primary_key=True)
    pedido_id: Mapped[int] = mapped_column(ForeignKey('pedidos.id'))
    producto_id: Mapped[int] = mapped_column(ForeignKey('productos.id'))
    cantidad: Mapped[int]
    precio_unitario: Mapped[Decimal] = mapped_column(Numeric(12,2))
    pedido: Mapped[Pedido] = relationship(back_populates='detalles')
