"""Cliente de prueba HTTP externo. Ejecutar contra una BD de demostración recién sembrada."""
import json, os, time
from pathlib import Path
from uuid import uuid4
import httpx

base=os.getenv('ABASTO_URL','http://127.0.0.1:8000').rstrip('/')
run=uuid4().hex
api='/api/v1'
results=[]

def request(client, label, method, path, expected, body=None, auth=None, key=None):
    headers={}
    if auth: headers['Authorization']='Bearer '+auth
    if key: headers['Idempotency-Key']=key
    kwargs={'headers':headers}
    if body is not None: kwargs['json']=body
    r=client.request(method,base+path,**kwargs)
    data=r.json()
    shown=dict(data,access_token='[oculto]') if isinstance(data,dict) and 'access_token' in data else data
    record=dict(caso=label,metodo=method,url=base+path,esperado=expected,obtenido=r.status_code,cuerpo=body,respuesta=shown,content_type=r.headers.get('content-type'))
    results.append(record)
    print('\n'+label+' | '+method+' '+base+path,flush=True)
    if key: print('Idempotency-Key: '+key)
    if auth: print('Authorization: Bearer [oculto]')
    if body is not None: print('JSON enviado: '+json.dumps(body,ensure_ascii=False))
    print('HTTP '+str(r.status_code)+' | Esperado: '+str(expected)+' | '+('OK' if r.status_code==expected else 'FALLO'))
    print('JSON recibido: '+json.dumps(shown,ensure_ascii=False,indent=2),flush=True)
    assert r.status_code==expected, record
    return data

def lines(n): return {'articulos':[{'producto_id':1,'cantidad':n}]}

def main():
    with httpx.Client(timeout=10,trust_env=False) as c:
        request(c,'01 Estado','GET','/health',200)
        a=request(c,'02 Acceso Ana','POST',api+'/auth/login',200,{'correo':'ana@ejemplo.test','contrasena':'Demo12345!'})['access_token']
        initial=request(c,'03 Catálogo','GET',api+'/productos?categoria_id=1',200)[0]['stock']
        assert initial>=2
        p=request(c,'04 Crear pedido','POST',api+'/pedidos',201,lines(2),a,run+'-create')
        path=api+'/pedidos/'+str(p['id'])
        assert p['total']=='379.80' and p['estado']=='CONFIRMADO'
        assert request(c,'05 Consultar pedido','GET',path,200,auth=a)['id']==p['id']
        assert request(c,'06 Modificar pedido','PATCH',path,200,lines(1),a)['total']=='189.90'
        assert request(c,'07 Cancelar pedido','DELETE',path,200,auth=a)['estado']=='CANCELADO'
        assert request(c,'08 Verificar inventario','GET',api+'/productos/1',200)['stock']==initial
        request(c,'09 Stock insuficiente','POST',api+'/pedidos',409,lines(999),a,run+'-stock')
        request(c,'10 Cantidad inválida','POST',api+'/pedidos',422,lines(0),a,run+'-invalid')
        request(c,'11 Listar mis pedidos','GET',api+'/pedidos',200,auth=a)
        b=request(c,'12 Acceso Luis','POST',api+'/auth/login',200,{'correo':'luis@ejemplo.test','contrasena':'Demo12345!'})['access_token']
        request(c,'13 Pedido ajeno','GET',path,404,auth=b)
    Path('evidencias').mkdir(exist_ok=True)
    Path('evidencias/http.json').write_text(json.dumps(results,indent=2,ensure_ascii=False),encoding='utf-8')
    print('\n13 solicitudes verificadas; inventario restituido.',flush=True)

if __name__=='__main__':main()
