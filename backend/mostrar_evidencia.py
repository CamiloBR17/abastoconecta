"""Muestra las respuestas registradas, sin simular solicitudes ni cambiar resultados."""
import json,sys,textwrap
from pathlib import Path
rows=json.loads(Path('evidencias/http.json').read_text(encoding='utf-8'))
print('ABASTOCONECTA  |  REGISTRO DE SOLICITUDES HTTP')
print('Origen: probar_http.py / evidencias/http.json\n')
for idx in map(int,sys.argv[1:]):
    r=rows[idx-1]
    print(r['caso']+'  |  '+r['metodo']+' '+r['url'])
    print(f"HTTP {r['obtenido']}  |  Esperado: {r['esperado']}  |  {r['content_type']}")
    if r['cuerpo'] is not None: print('Enviado: '+json.dumps(r['cuerpo'],ensure_ascii=False))
    print('Recibido:')
    s=json.dumps(r['respuesta'],ensure_ascii=False,separators=(', ',': '))
    print('\n'.join(textwrap.wrap(s,width=91,break_long_words=False,break_on_hyphens=False)))
    print()
