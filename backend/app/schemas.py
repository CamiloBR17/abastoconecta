"""Esquemas de entrada y validaciones de la API REST."""
from pydantic import BaseModel, Field, model_validator

class Acceso(BaseModel):
    correo: str
    contrasena: str

class Linea(BaseModel):
    producto_id: int = Field(gt=0)
    cantidad: int = Field(gt=0,le=10000)

class PedidoDatos(BaseModel):
    articulos: list[Linea] = Field(min_length=1,max_length=50)
    @model_validator(mode='after')
    def articulos_unicos(self):
        ids=[a.producto_id for a in self.articulos]
        if len(ids)!=len(set(ids)):
            raise ValueError('No repitas un producto en el mismo pedido')
        return self

class PedidoCambios(BaseModel):
    articulos: list[Linea] = Field(min_length=1,max_length=50)
    @model_validator(mode='after')
    def articulos_unicos(self):
        ids=[a.producto_id for a in self.articulos]
        if len(ids)!=len(set(ids)):
            raise ValueError('No repitas un producto en el mismo pedido')
        return self
