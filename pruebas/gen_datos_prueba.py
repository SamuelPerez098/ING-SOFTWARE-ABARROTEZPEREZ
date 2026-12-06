"""
Genera app/src/main/res/raw/datos_prueba.csv  (1000 productos para probar el módulo de IA).
Determinista (semilla fija). Uso:  python3 pruebas/gen_datos_prueba.py

Columnas: codigo_barras,nombre,descripcion,precio_compra,precio_venta,stock,dias_cad1,dias_cad2,cant_lote2
  - dias_cad*: días respecto a HOY (negativo = ya caducado). La app los convierte a dd/MM/yy al cargar.
  - Marca: todos los registros terminan en _Prueba (código de barras y descripción);
    los nombres son reales (sin sufijo).
"""
import random, math, os, csv

MARCA = "_Prueba"
rng = random.Random(2026)

def r05(x):          # redondea a múltiplos de 0.5
    return round(x * 2) / 2

# (categoría, base, [sabores/variantes], [(presentación, costo)], perecedero, (vida_min, vida_max) en días)
F = []
def fam(cat, base, flavors, sizes, perec=False, vida=(0, 0)):
    F.append((cat, base, flavors, sizes, perec, vida))

S = lambda *p: list(p)
# ── Bebidas
fam("Bebidas","Coca-Cola",[""],S(("235ml",7),("355ml",10),("600ml",13),("1L",16),("1.5L",20),("2L",24),("2.5L",28),("3L",33)),True,(60,240))
fam("Bebidas","Pepsi",[""],S(("355ml",9),("600ml",12),("1L",15),("2L",22),("3L",30)),True,(60,240))
fam("Bebidas","Sprite",[""],S(("355ml",9),("600ml",12),("2L",22),("2.5L",26)),True,(60,240))
fam("Bebidas","Fanta",["Naranja","Uva","Fresa"],S(("355ml",9),("600ml",12),("2L",22)),True,(60,240))
fam("Bebidas","Jarritos",["Mandarina","Tamarindo","Limón","Piña","Fresa","Jamaica","Toronja","Guayaba"],S(("370ml",8),("600ml",12),("1.5L",19)),True,(90,300))
fam("Bebidas","Boing",["Mango","Guayaba","Fresa","Uva","Manzana","Tamarindo"],S(("250ml",7),("500ml",11),("1.5L",20)),True,(90,300))
fam("Bebidas","Jumex Néctar",["Mango","Durazno","Manzana","Guayaba","Pera","Piña","Naranja"],S(("335ml",8),("473ml",11),("1L",19)),True,(120,360))
fam("Bebidas","Agua Ciel",["Natural","Mineralizada"],S(("355ml",5),("600ml",7),("1L",10),("1.5L",13),("2L",15)),True,(180,540))
fam("Bebidas","Gatorade",["Naranja","Uva","Frutos Rojos","Limón","Mandarina","Manzana"],S(("500ml",14),("600ml",16),("1L",24)),True,(150,360))
fam("Bebidas","Powerade",["Moras","Naranja","Uva","Mandarina"],S(("600ml",14),("1L",22)),True,(150,360))
fam("Bebidas","Monster",["Verde","Mango Loco","Ultra Blanco","Ultra Rosa"],S(("473ml",27)),True,(150,360))
fam("Bebidas","Red Bull",["Regular","Sin Azúcar","Tropical"],S(("250ml",30),("355ml",40)),True,(150,360))
fam("Bebidas","Café Soluble Nescafé",["Clásico","Descafeinado","Decaf Suave"],S(("28g",14),("57g",30),("120g",58),("170g",78)),True,(300,720))
fam("Bebidas","Chocolate en Polvo",["Choco Milk","Nesquik","Ovaltine"],S(("200g",30),("400g",55),("1kg",110)),True,(240,540))
fam("Bebidas","Leche Lala",["Entera","Light","Deslactosada","Descremada","Deslactosada Light"],S(("250ml",9),("500ml",13),("1L",21)),True,(20,120))
fam("Bebidas","Leche Alpura",["Entera","Light","Deslactosada","Clásica"],S(("1L",21),("1.5L",30)),True,(20,120))
fam("Bebidas","Yakult",["Original","Light"],S(("5 pzas",26),("8 pzas",40),("10 pzas",52)),True,(10,40))
fam("Bebidas","Té Lipton",["Limón","Durazno","Frutos Rojos","Jazmín"],S(("500ml",11),("600ml",13),("1.5L",21)),True,(150,360))
fam("Bebidas","Electrolit",["Fresa","Uva","Coco","Naranja-Mandarina","Limón","Maracuyá"],S(("355ml",19),("625ml",26),("1L",36)),True,(200,500))
# ── Botanas
fam("Botanas","Sabritas",["Original","Adobadas","Limón","Crema y Especias","Flamin Hot","Sal y Limón","Chile y Limón"],S(("30g",9),("45g",12),("62g",16),("120g",26),("170g",35)),True,(30,100))
fam("Botanas","Doritos",["Nacho","Pizzerola","Incógnita","Flamin Hot","Dinamita","Diablo"],S(("45g",12),("62g",16),("150g",30),("200g",38)),True,(30,100))
fam("Botanas","Cheetos",["Torciditos","Puffs","Bolitas","Flamin Hot","Colmillos","Poffs Queso"],S(("35g",9),("52g",13),("115g",24)),True,(30,100))
fam("Botanas","Ruffles",["Queso","Original","Sal y Limón","Cheddar y Jalapeño"],S(("45g",13),("73g",19),("145g",30)),True,(30,100))
fam("Botanas","Takis",["Fuego","Nitro","Azul Heat","Original","Crunchy Fajitas","Guacamole","Xplosion"],S(("56g",13),("90g",19),("180g",33),("280g",46)),True,(60,180))
fam("Botanas","Rancheritos",["Original","Picante"],S(("40g",9),("65g",14),("150g",27)),True,(30,100))
fam("Botanas","Churrumais",["Limón","Flamin Hot","Chile y Limón"],S(("45g",9),("80g",14)),True,(30,100))
fam("Botanas","Cacahuates",["Japoneses","Salados","con Chile","Enchilados","Garapiñados"],S(("40g",8),("100g",16),("200g",29),("500g",62)),True,(60,200))
fam("Botanas","Palomitas Act II",["Mantequilla","Natural","Caramelo"],S(("1 pza",12),("3 pzas",30)),True,(90,300))
fam("Botanas","Papas Barcel",["Chip's Sal","Chip's Fuego","Hot Nuts","Takis Mix","Big Mix","Kispitas"],S(("40g",9),("80g",15),("150g",25)),True,(45,120))
# ── Galletas y Pan
fam("Galletas","Gamesa Marías",[""],S(("170g",14),("340g",25),("600g",42)),True,(90,240))
fam("Galletas","Gamesa Emperador",["Chocolate","Limón","Vainilla","Nuez"],S(("85g",9),("200g",18),("400g",32)),True,(90,240))
fam("Galletas","Gamesa Saladitas",[""],S(("100g",9),("250g",19),("500g",34)),True,(90,240))
fam("Galletas","Gamesa Chokis",["Original","Choco Chips","Avena"],S(("70g",9),("150g",17),("300g",31)),True,(90,240))
fam("Galletas","Oreo",["Original","Doble Crema","Fresa","Golden"],S(("38g",8),("117g",15),("432g",44)),True,(90,240))
fam("Galletas","Marinela",["Gansito","Pingüinos","Submarinos","Barritas Fresa","Barritas Piña","Rocko","Triki Trakes","Pastelito Chocolate","Mantecadas Nuez","Rollo Fresa"],S(("1 pza",11),("2 pzas",19),("4 pzas",32)),True,(10,45))
fam("Galletas","Príncipe",["Chocolate","Fresa","Vainilla"],S(("50g",8),("100g",14),("200g",26)),True,(90,240))
fam("Galletas","Mamut",["Chocolate","Vainilla"],S(("60g",8),("120g",14)),True,(90,240))
fam("Galletas","Cereal Kellogg's",["Zucaritas","Choco Krispis","Corn Flakes","Froot Loops","Special K","Apple Jacks"],S(("120g",24),("300g",50),("500g",76),("680g",98)),True,(180,360))
fam("Galletas","Cereal Nestlé",["Cheerios","Chocapic","Nesquik","Fitness","Lion"],S(("150g",30),("350g",58),("500g",78)),True,(180,360))
fam("Galletas","Pan Bimbo",["Blanco Grande","Blanco Chico","Integral","Multigrano","Silueta","Tostado"],S(("1 pza",33)),True,(5,16))
fam("Galletas","Tortillinas Tía Rosa",["Harina","Integral","Maíz"],S(("10 pzas",21),("20 pzas",36)),True,(8,20))
fam("Galletas","Pan Dulce Panadería",["Concha","Cuernito","Oreja","Dona Azúcar","Mantecada","Polvorón"],S(("1 pza",5),("6 pzas",27),("12 pzas",48)),True,(2,6))
# ── Dulces
fam("Dulces","Mazapán De la Rosa",["Original","Chocolate","Fresa"],S(("1 pza",3),("12 pzas",35),("30 pzas",85)),True,(120,360))
fam("Dulces","Pulparindo",["Original","Extra Picante","Sandía","Mango"],S(("1 pza",2),("10 pzas",19),("20 pzas",36)),True,(120,360))
fam("Dulces","Panditas",["Gomitas Ositos","Gomitas Frutales","Gomitas Ácidas"],S(("30g",7),("100g",16),("200g",29)),True,(150,360))
fam("Dulces","Skittles",["Original","Ácido","Tropical"],S(("38g",12),("61g",17),("174g",42)),True,(150,360))
fam("Dulces","Lunetas",["Chocolate","Cajeta"],S(("40g",9),("100g",19)),True,(150,360))
fam("Dulces","Paleta Payaso",["Original","Fresa","Vainilla"],S(("1 pza",9),("12 pzas",100)),True,(150,360))
fam("Dulces","Chicles Trident",["Menta","Hierbabuena","Fresa","Sandía","Canela"],S(("1 paq",5),("8 paq",38)),True,(240,540))
fam("Dulces","Chocolate Carlos V",["Original","Almendras","Blanco"],S(("20g",7),("40g",12),("125g",30)),True,(120,300))
fam("Dulces","Chocolate Abuelita",["Tablillas","Instantáneo","Almendras"],S(("90g",19),("360g",64),("540g",90)),True,(300,600))
fam("Dulces","Duvalín",["Avellana","Fresa","Vainilla","Cajeta"],S(("1 pza",5),("10 pzas",42)),True,(90,240))
fam("Dulces","Hershey's",["Barra Leche","Barra Almendras","Kisses","Syrup Chocolate"],S(("43g",14),("100g",29),("200g",50)),True,(150,360))
fam("Dulces","Tamarindo Candy",["Enchilado","Salvadora","Paleta Tamarindo","Bolita"],S(("10 pzas",13),("20 pzas",24),("50 pzas",55)),True,(120,300))
# ── Abarrotes
fam("Abarrotes","Arroz Morelos",["Extra","Blanco Grano Largo"],S(("500g",14),("1kg",25),("2kg",46)),False)
fam("Abarrotes","Frijol",["Negro","Flor de Mayo","Pinto","Bayo","Peruano"],S(("500g",19),("1kg",34),("2kg",64)),False)
fam("Abarrotes","Azúcar",["Estándar","Morena","Refinada","Glass"],S(("500g",12),("1kg",22),("2kg",41),("5kg",95)),False)
fam("Abarrotes","Sal La Fina",["Refinada","Yodada","Molida","de Grano"],S(("500g",8),("1kg",13),("2kg",22)),False)
fam("Abarrotes","Aceite",["Nutrioli","1-2-3","Capullo","Patrona","Mazola"],S(("500ml",24),("900ml",38),("1L",42),("1.8L",70),("4L",120)),False)
fam("Abarrotes","Harina de Trigo",["Selecta","Tres Estrellas","Maseca Maíz","Maizena"],S(("500g",14),("1kg",25),("2kg",46)),False)
fam("Abarrotes","Sopa La Moderna",["Codito","Fideo","Espagueti","Letras","Estrellas","Plumas","Tornillo","Concha","Coditos Grandes","Tallarín"],S(("200g",8),("500g",18)),False)
fam("Abarrotes","Atún Dolores",["en Agua","en Aceite","con Chipotle","Light","con Jalapeño"],S(("140g",17),("295g",32)),False)
fam("Abarrotes","Atún Tuny",["en Agua","en Aceite","con Chile","Ensalada"],S(("140g",14),("295g",27)),False)
fam("Abarrotes","Sardina Calmex",["en Tomate","en Aceite","con Chile","Picosa"],S(("155g",16),("425g",32)),False)
fam("Abarrotes","La Costeña",["Chile Jalapeño","Chile Chipotle","Chiles en Rajas","Frijoles Refritos","Puré de Tomate","Elote en Grano","Champiñones","Chile Serrano"],S(("220g",14),("380g",20),("800g",36)),False)
fam("Abarrotes","Salsa Valentina",["Etiqueta Negra","Etiqueta Amarilla","Extra Picante","Botanera"],S(("150ml",9),("370ml",15),("1L",34),("4L",95)),False)
fam("Abarrotes","Tajín",["Clásico","Habanero","Sin Sal","Chamoy"],S(("45g",13),("142g",25),("400g",52)),False)
fam("Abarrotes","Mayonesa",["McCormick","Hellmann's","Kraft","Nacional"],S(("105g",14),("190g",23),("390g",38),("725g",58)),True,(120,300))
fam("Abarrotes","Catsup",["Del Fuerte","Heinz","McCormick"],S(("200g",13),("397g",24),("750g",38)),True,(240,500))
fam("Abarrotes","Mostaza McCormick",[""],S(("120g",14),("225g",21)),True,(300,600))
fam("Abarrotes","Consomé Knorr Suiza",["Pollo","Res","Camarón","Tomate"],S(("12 cubos",22),("24 cubos",38),("Polvo 200g",34)),False)
fam("Abarrotes","Avena",["Quaker","Maizena","Nestum","La Hacienda"],S(("400g",24),("800g",42),("1kg",52)),False)
fam("Abarrotes","Café Molido",["Legal","Nescafé Dolca","Café Tostado Veracruz","Café de Olla"],S(("100g",24),("250g",52),("500g",95)),True,(180,420))
fam("Abarrotes","Lentejas y Granos",["Lenteja","Garbanzo","Haba","Alubia","Chícharo"],S(("500g",21),("1kg",38)),False)
fam("Abarrotes","Especias",["Pimienta Negra","Orégano","Comino","Canela Molida","Laurel","Ajo en Polvo","Chile Guajillo","Chile Ancho"],S(("20g",8),("50g",15),("100g",26)),False)
fam("Abarrotes","Gelatina D'Gari",["Fresa","Limón","Uva","Cereza","Piña","Naranja"],S(("120g",11),("250g",19)),False)
fam("Abarrotes","Sazonador Maggi",["Jugo","Salsa Inglesa","Sazón Pollo","Sazón Res"],S(("100ml",13),("200ml",21),("1L",65)),False)
fam("Abarrotes","Vinagre y Aderezos",["Vinagre Blanco","Vinagre Manzana","Vinagre Piña","Aderezo Ranch","Aderezo César"],S(("250ml",11),("500ml",18),("1L",30)),False)
# ── Lácteos y refrigerados
fam("Lácteos","Yogurt Danone",["Fresa","Durazno","Natural","Vainilla","Manzana","Piña Coco"],S(("125g",8),("240g",14),("900g",36),("1kg",40)),True,(12,45))
fam("Lácteos","Yogurt Alpura",["Fresa","Natural","Durazno","Bebible Fresa","Bebible Durazno"],S(("125g",8),("220g",12),("1L",32)),True,(12,45))
fam("Lácteos","Queso",["Oaxaca","Panela","Manchego","Fresco","Cotija","Chihuahua","Asadero","Crema Philadelphia"],S(("200g",32),("400g",58),("1kg",125)),True,(10,45))
fam("Lácteos","Crema Lala",["Ácida","Natural","Light"],S(("200ml",15),("450ml",28),("900ml",50)),True,(12,35))
fam("Lácteos","Mantequilla",["Lala","Gloria","Alpura","Mantequilla sin Sal"],S(("90g",16),("225g",32),("400g",55)),True,(30,100))
fam("Lácteos","Huevo San Juan",["Blanco","Rojo","Orgánico"],S(("12 pzas",32),("18 pzas",46),("30 pzas",72)),True,(10,28))
fam("Lácteos","Jamón y Salchicha",["Jamón Virginia Fud","Jamón de Pavo Fud","Salchicha Viena Fud","Salchicha Pavo San Rafael","Chorizo Argentino","Tocino Ahumado"],S(("200g",32),("400g",58),("1kg",110)),True,(8,30))
# ── Limpieza
fam("Limpieza","Jabón Zote",["Rosa","Blanco","Rosa Barra Grande"],S(("200g",10),("400g",17),("800g",29)),False)
fam("Limpieza","Fabuloso",["Lavanda","Marino","Fresca Primavera","Cítricos","Maracuyá","Frutos Rojos"],S(("500ml",15),("1L",25),("2L",43),("5L",98)),False)
fam("Limpieza","Cloralex",["Regular","Con Aroma Limón","Gel"],S(("500ml",9),("1L",15),("2L",25),("4L",45)),False)
fam("Limpieza","Pinol",["Original","Lavanda","Bosque"],S(("500ml",15),("1L",25),("3L",64)),False)
fam("Limpieza","Suavitel",["Primavera","Aroma Mágico","Sol de Verano","Frescura Azul"],S(("400ml",17),("850ml",30),("1.8L",52),("3L",80)),False)
fam("Limpieza","Detergente Ariel",["Regular","Downy","Revitablanco","Líquido"],S(("500g",23),("1kg",42),("2kg",78),("4kg",150)),False)
fam("Limpieza","Detergente Foca",["Regular","Floral","Antibacterial"],S(("500g",15),("1kg",27),("2kg",50),("5kg",120)),False)
fam("Limpieza","Detergente Roma",["Regular","Floral"],S(("500g",14),("1kg",26),("5kg",110)),False)
fam("Limpieza","Lavatrastes Axion",["Limón","Aloe","Naranja","Líquido Antibacterial"],S(("400ml",19),("750ml",30),("1.2L",44)),False)
fam("Limpieza","Salvo",["Limón","Original","Polvo Manos"],S(("500g",21),("900g",34),("1.5kg",55)),False)
fam("Limpieza","Vel Rosita",["Original","Lavanda"],S(("1 pza",8),("3 pzas",20),("10 pzas",60)),False)
fam("Limpieza","Papel Aluminio y Bolsas",["Papel Aluminio","Papel Encerado","Bolsas Basura Chica","Bolsas Basura Grande","Bolsas Zipper","Film Plástico"],S(("1 pza",19),("Paquete",35)),False)
fam("Limpieza","Escoba y Trapeador",["Escoba Plástica","Escoba de Mijo","Trapeador Algodón","Recogedor","Cubeta","Jerga"],S(("1 pza",32),("Reforzado",58)),False)
fam("Limpieza","Esponja y Fibra",["Esponja Doble Uso","Fibra Verde","Fibra Metálica","Esponja Baño"],S(("1 pza",5),("3 pzas",13),("6 pzas",24)),False)
fam("Limpieza","Aromatizante Glade",["Lavanda","Brisa Marina","Vainilla","Cítrico","Floral"],S(("360ml",42),("Gel 70g",24)),False)
fam("Limpieza","Raid Insecticida",["Mata Moscas","Mata Cucarachas","Mata Hormigas","Mata Mosquitos"],S(("230g",36),("360g",52),("400ml",58)),False)
# ── Higiene
fam("Higiene","Papel Higiénico",["Regio","Suave","Petalo","Kleenex","Familia"],S(("4 rollos",24),("12 rollos",65),("24 rollos",120)),False)
fam("Higiene","Pasta Dental Colgate",["Triple Acción","Total 12","Herbal","Niños","Máxima Protección"],S(("75ml",19),("100ml",27),("150ml",39)),False)
fam("Higiene","Shampoo",["Head & Shoulders","Sedal","Pantene","Caprice","Herbal Essences","Tío Nacho"],S(("180ml",30),("375ml",52),("700ml",88)),False)
fam("Higiene","Jabón de Tocador",["Palmolive","Dove","Protex","Lux","Rexona","Camay"],S(("1 pza",11),("3 pzas",30),("4 pzas",42)),False)
fam("Higiene","Desodorante",["Rexona","Axe","Dove","Speed Stick","Old Spice"],S(("Roll-on 50ml",28),("Spray 150ml",48),("Barra 50g",32)),False)
fam("Higiene","Toallas Sanitarias",["Saba","Kotex Nocturna","Always","Kotex Ultra"],S(("10 pzas",19),("30 pzas",48)),False)
fam("Higiene","Pañales",["Huggies Etapa 1","Huggies Etapa 2","Huggies Etapa 3","Pampers Etapa 3","Pampers Etapa 4","Chicolastic"],S(("Chico 20 pzas",70),("Mediano 40 pzas",130),("Grande 80 pzas",235)),False)
fam("Higiene","Rastrillo",["Gillette Prestobarba","Bic Comfort","Schick"],S(("1 pza",9),("3 pzas",24),("5 pzas",39)),False)
fam("Higiene","Cuidado Personal",["Cotonetes","Algodón","Cepillo Dental","Enjuague Bucal","Hilo Dental","Gel para Cabello","Crema Corporal","Talco"],S(("Chico",14),("Mediano",25),("Grande",44)),False)
# ── Papelería
fam("Papelería","Libreta Profesional",["Roja","Azul","Verde","Negra","Morada","Naranja","Amarilla","Rosa"],S(("100 hojas",22),("200 hojas",38)),False)
fam("Papelería","Cuaderno Scribe",["Cuadro Grande","Cuadro Chico","Raya","Blanco","Francesa"],S(("100 hojas",20),("200 hojas",36)),False)
fam("Papelería","Pluma Bic",["Cristal Azul","Cristal Negra","Cristal Roja","Gel Azul","Gel Negra"],S(("1 pza",5),("Paq. 4",18),("Paq. 12",48)),False)
fam("Papelería","Lápiz Mirado",["No. 2","No. 2½","Dixon Triángulo","Bicolor"],S(("1 pza",3),("Caja 12",28)),False)
fam("Papelería","Colores y Marcadores",["Colores Crayola","Marcadores Sharpie","Crayones","Plumones Aqua","Marca Textos"],S(("12 pzas",32),("24 pzas",58),("36 pzas",85)),False)
fam("Papelería","Pegamento y Tijeras",["Resistol Blanco","Pritt Barra","Tijeras Escolares","Cinta Adhesiva","Cinta Masking","Silicón Líquido"],S(("Chico",9),("Mediano",18),("Grande",34)),False)
fam("Papelería","Hojas y Sobres",["Hojas Blancas Carta","Hojas de Color","Sobres Manila","Fólder Carta","Cartulina Blanca","Papel Bond Pliego"],S(("10 pzas",8),("50 pzas",30),("100 pzas",52)),False)
fam("Papelería","Mochila y Escolar",["Borrador","Sacapuntas","Regla 30cm","Compás","Calculadora","Lonchera"],S(("Económico",9),("Estándar",24),("Reforzado",52)),False)
# ── Mascotas / otros
fam("Mascotas","Alimento Perro",["Pedigree Adulto","Pedigree Cachorro","Dog Chow Adulto","Purina Cachorro","Ganador Adulto"],S(("1kg",39),("4kg",135),("9kg",270),("20kg",520)),False)
fam("Mascotas","Alimento Gato",["Whiskas Pescado","Whiskas Carne","Cat Chow Adulto","Friskies Salmón"],S(("500g",30),("1.5kg",78),("3kg",145)),False)
fam("Otros","Pilas y Focos",["Pilas AA Duracell","Pilas AAA Duracell","Pilas AA Eveready","Foco LED 9W","Foco LED 12W","Pila 9V"],S(("2 pzas",24),("4 pzas",44),("1 pza",32)),False)
fam("Otros","Veladoras y Cerillos",["Veladora Blanca","Veladora San Judas","Cerillos Clásicos","Encendedor","Vela Aromática","Incienso"],S(("1 pza",12),("Paq. 6",42)),False)
fam("Otros","Recargas y Servicios",["Tarjeta Telcel","Tarjeta Movistar","Tarjeta AT&T","Tarjeta Unefon"],S(("$20",19),("$50",48),("$100",96),("$200",192)),False)

# ───────── expandir combinaciones
combos = []
for cat, base, flavors, sizes, perec, vida in F:
    for fl in flavors:
        for (lab, cost) in sizes:
            nombre = " ".join(x for x in (base, fl, lab) if x)
            combos.append((cat, nombre, cost, perec, vida))
names = [c[1] for c in combos]
assert len(set(names)) == len(names), "nombres repetidos"
print("combinaciones disponibles:", len(combos))
assert len(combos) >= 1000

rng.shuffle(combos)
sel = combos[:1000]
sel.sort(key=lambda c: (c[0], c[1]))

rows = []
for i, (cat, nombre, cost, perec, vida) in enumerate(sel, 1):
    compra = max(1.0, r05(cost * rng.uniform(0.92, 1.08)))
    margen = rng.uniform(1.15, 1.45) if cost < 100 else rng.uniform(1.10, 1.30)
    venta = r05(compra * margen)
    while venta <= compra:
        venta += 0.5
    # stock
    x = rng.random()
    stock = 0 if x < 0.08 else rng.randint(1, 5) if x < 0.20 else rng.randint(6, 20) if x < 0.35 else rng.randint(21, 150)
    if perec and cost >= 30:
        stock = min(stock, 40)
    d1 = d2 = c2 = ""
    if perec and stock > 0:
        v = rng.random()
        vmin, vmax = vida
        if v < 0.06:   dd = rng.randint(-40, -1)               # ya caducado
        elif v < 0.20: dd = rng.randint(0, 14)                  # caduca en 2 semanas
        elif v < 0.40: dd = rng.randint(15, 45)
        else:          dd = rng.randint(max(46, vmin), max(60, vmax))
        d1 = dd
        if stock >= 8 and rng.random() < 0.15:                  # segundo lote más lejano
            d2 = dd + rng.randint(20, 120)
            c2 = rng.randint(2, stock // 2)
    codigo = f"7501{i:06d}{MARCA}"
    rows.append([codigo, nombre, f"{cat}{MARCA}", f"{compra:.2f}", f"{venta:.2f}", stock, d1, d2, c2])

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw", "datos_prueba.csv")
os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, "w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, lineterminator="\n")
    w.writerow(["codigo_barras","nombre","descripcion","precio_compra","precio_venta","stock","dias_cad1","dias_cad2","cant_lote2"])
    w.writerows(rows)
print("escrito", os.path.normpath(out), len(rows), "filas")
