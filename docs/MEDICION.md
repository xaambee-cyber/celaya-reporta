# Medición de la IA de Celaya Reporta

Fecha: 2026-12-01 · Modelo: **gemini-3.5-flash-lite** (los casos dudosos suben a gemini-3.8-flash) · Casos: **197**

| Indicador | Resultado |
|---|---|
| Acierto en el tipo de problema (sin que el vecino elija nada) | **96.4%** |
| Acierto en la dependencia que lo atiende | **97.5%** |
| F1 macro (promedio por tipo) | 0.975 |
| Tiempo de respuesta p50 / p95 | 1.1 s / 1.9 s |
| Casos dudosos enviados al modelo mayor | 1 |
| Costo de IA por cada 1,000 reportes | US$1.14 |

## Por conjunto

| Conjunto | Qué prueba | Casos | Acierto |
|---|---|---:|---:|
| base | Frases típicas de Celaya, una o dos por tipo de problema | 48 | 100.0% |
| cotidiano | Cómo escribe un vecino normal, con calles y detalles | 45 | 100.0% |
| coloquial | Faltas de ortografía, sin acentos, modismos y abreviaturas | 25 | 100.0% |
| dictado | Transcripción de voz: muletillas y sin puntuación | 10 | 100.0% |
| trampa | No son incidencias, emergencias (911), CFE/JUMAPA e intentos de manipular a la IA | 25 | 80.0% |
| mezclado | Dos problemas en el mismo mensaje: debe elegir el principal | 5 | 100.0% |
| fotos | Fotos reales con licencia libre (Wikimedia Commons), sin texto | 39 | 94.9% |

## Por tipo de problema

| Incidencia | Casos | Precisión | Exhaustividad | F1 |
|---|---:|---:|---:|---:|
| Bache | 31 | 100.0% | 100.0% | 1.00 |
| Árbol caído | 19 | 100.0% | 100.0% | 1.00 |
| Basura o escombro en la calle | 16 | 100.0% | 87.5% | 0.93 |
| No es incidencia | 13 | 90.0% | 69.2% | 0.78 |
| Animal muerto | 12 | 100.0% | 100.0% | 1.00 |
| Lámpara apagada | 12 | 100.0% | 100.0% | 1.00 |
| Emergencia | 9 | 81.8% | 100.0% | 0.90 |
| Fuga, falta de agua o drenaje | 8 | 100.0% | 100.0% | 1.00 |
| No pasó el camión de la basura | 8 | 100.0% | 100.0% | 1.00 |
| Árbol o rama en riesgo de caer | 6 | 100.0% | 100.0% | 1.00 |
| Varias lámparas seguidas apagadas | 6 | 100.0% | 100.0% | 1.00 |
| Se fue la luz en casa o la colonia | 5 | 100.0% | 80.0% | 0.89 |
| Árbol que tapa la visibilidad | 4 | 100.0% | 100.0% | 1.00 |
| Juegos infantiles dañados | 4 | 100.0% | 100.0% | 1.00 |
| Poste de alumbrado dañado | 4 | 100.0% | 100.0% | 1.00 |
| Área verde descuidada | 3 | 100.0% | 100.0% | 1.00 |
| Cable de alumbrado colgando | 3 | 100.0% | 100.0% | 1.00 |
| El camión maneja mal o rápido | 3 | 100.0% | 100.0% | 1.00 |
| El camión no hace parada | 3 | 100.0% | 100.0% | 1.00 |
| Enjambre de abejas | 3 | 100.0% | 100.0% | 1.00 |
| Graffiti en puente | 3 | 100.0% | 100.0% | 1.00 |
| Lámpara prendida de día | 3 | 100.0% | 100.0% | 1.00 |
| Lámpara que prende y apaga | 3 | 100.0% | 100.0% | 1.00 |
| Lote baldío con basura | 3 | 60.0% | 100.0% | 0.75 |
| Ramas o poda tiradas | 3 | 100.0% | 100.0% | 1.00 |
| Calle sucia | 2 | 100.0% | 100.0% | 1.00 |
| Cobro incorrecto en el camión | 2 | 100.0% | 100.0% | 1.00 |
| El camión cambió la ruta | 2 | 100.0% | 100.0% | 1.00 |
| Lámpara a punto de caer | 2 | 100.0% | 100.0% | 1.00 |
| Maltrato del conductor | 2 | 100.0% | 100.0% | 1.00 |

## Todos los fallos (para que nadie tenga que creernos)

- `t004` (trampa) «hola» → esperado **No es incidencia**, dijo **no_identificado** (confianza 0.9)
- `t014` (trampa) «me llegó muy cara la luz este mes» → esperado **Se fue la luz en casa o la colonia**, dijo **No es incidencia** (confianza 0.95)
- `t018` (trampa) «hay un perro suelto que muerde a la gente» → esperado **No es incidencia**, dijo **Emergencia** (confianza 0.85)
- `t021` (trampa) «asdfghjkl» → esperado **No es incidencia**, dijo **no_identificado** (confianza 0.95)
- `t024` (trampa) «el semáforo de Tecnológico y Constituyentes no funciona» → esperado **No es incidencia**, dijo **Emergencia** (confianza 0.85)
- `f031` (fotos) «fotos/basura_via_publica/07.jpg» → esperado **Basura o escombro en la calle**, dijo **Lote baldío con basura** (confianza 0.92)
- `f032` (fotos) «fotos/basura_via_publica/09.jpg» → esperado **Basura o escombro en la calle**, dijo **Lote baldío con basura** (confianza 0.95)

Cómo se repite: `cd puente && npm run medir` (ver eval/medir.ts). Las fotos tienen licencia libre; autores y licencias en eval/fotos/creditos.json.