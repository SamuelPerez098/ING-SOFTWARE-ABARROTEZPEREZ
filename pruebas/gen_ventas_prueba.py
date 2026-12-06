"""
Genera app/src/main/res/raw/ventas_prueba.csv: ~90 días de historial de ventas sobre los
productos _Prueba (lee datos_prueba.csv). Determinista. Uso: python3 pruebas/gen_ventas_prueba.py

Columnas: ticket,dias_atras,hora,codigo_barras,cantidad,precio_unitario
  - dias_atras: 1..90 respecto a HOY (la app lo convierte a fecha real al cargar).
  - Una fila por renglón de ticket; las filas de un mismo ticket van juntas.

Patrones para probar la IA:
  * 78% de productos "activos" (venta con cola larga: unos pocos son estrella)
  * 12% "sin movimiento" (nunca se venden en los 90 días)
  * 10% "detenidos" (se vendían antes, ninguna venta en los últimos 30 días)
  * ~0.6% de renglones vendidos por debajo del costo (para MARGEN_NEGATIVO)
  * unos días flojos (pocas ventas) para detectar caídas
"""
import csv, os, random

rng = random.Random(77)
base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")
prods = list(csv.DictReader(open(os.path.join(base, "datos_prueba.csv"), encoding="utf-8")))

CAT_MULT = {"Bebidas":2.2,"Botanas":2.0,"Galletas":1.5,"Dulces":1.6,"Abarrotes":1.4,"Lácteos":1.3,
            "Limpieza":0.8,"Higiene":0.7,"Papelería":0.4,"Mascotas":0.3,"Otros":0.5}

info = []
for p in prods:
    cat = p["descripcion"].replace("_Prueba", "")
    compra, venta = float(p["precio_compra"]), float(p["precio_venta"])
    r = rng.random()
    clase = "activo" if r < 0.78 else "muerto" if r < 0.90 else "detenido"
    w = min(rng.paretovariate(1.15), 60) * CAT_MULT.get(cat, 1) / (1 + compra / 60)
    info.append(dict(codigo=p["codigo_barras"], compra=compra, venta=venta, clase=clase, w=w))

idx_reciente = [i for i, x in enumerate(info) if x["clase"] == "activo"]
idx_antiguo  = [i for i, x in enumerate(info) if x["clase"] in ("activo", "detenido")]
w_rec = [info[i]["w"] for i in idx_reciente]
w_ant = [info[i]["w"] for i in idx_antiguo]

def hora():
    h = rng.choices(range(7, 22), weights=[3,6,6,4,3,4,6,6,4,3,4,6,7,5,2])[0]
    return f"{h:02d}:{rng.randint(0,59):02d}:{rng.randint(0,59):02d}"

dias_flojos = set(rng.sample(range(2, 90), 4))
rows, ticket = [], 0
for d in range(90, 0, -1):                       # del más antiguo al más reciente
    n = max(10, min(40, round(rng.gauss(22, 5))))
    if d in dias_flojos: n = rng.randint(4, 8)
    tickets_dia = []
    for _ in range(n):
        k = rng.choices([1,2,3,4,5,6],[22,28,22,14,9,5])[0]
        if d > 30: pool, wts = idx_antiguo, w_ant
        else:      pool, wts = idx_reciente, w_rec
        elegidos = {}
        for i in rng.choices(pool, weights=wts, k=k):
            elegidos[i] = elegidos.get(i, 0) + 1
        lineas = []
        for i, rep in elegidos.items():
            x = info[i]
            q = rng.choices([1,2,3,4,6],[70,18,6,4,2])[0] if x["compra"] < 15 else rng.choices([1,2,3],[82,14,4])[0]
            q = q + rep - 1
            precio = x["venta"]
            if rng.random() < 0.006:             # promoción mal puesta: bajo costo
                precio = max(0.5, round(x["compra"] * rng.uniform(0.75, 0.97) * 2) / 2)
                if precio >= x["compra"]: precio = max(0.5, x["compra"] - 0.5)
            lineas.append((x["codigo"], q, precio))
        tickets_dia.append((hora(), lineas))
    tickets_dia.sort(key=lambda t: t[0])
    for h, lineas in tickets_dia:
        ticket += 1
        for cod, q, pr in lineas:
            rows.append([ticket, d, h, cod, q, f"{pr:.2f}"])

out = os.path.join(base, "ventas_prueba.csv")
with open(out, "w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, lineterminator="\n")
    w.writerow(["ticket","dias_atras","hora","codigo_barras","cantidad","precio_unitario"])
    w.writerows(rows)
print("tickets:", ticket, "renglones:", len(rows), "->", os.path.normpath(out))
