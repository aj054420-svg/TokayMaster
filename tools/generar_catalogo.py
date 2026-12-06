#!/usr/bin/env python3
"""Genera catalog.json para la app Android Tokay Master.

Lee el contenido REAL de ~/workspace/goals/tokay-master-fondos-y-tonos/hidden_files/
y escribe el catálogo en ~/workspace/goals/tokay-master-fondos-y-tonos/pwa-site/tokay/catalog.json
(el archivo que la app descarga de GitHub Pages).

Fuentes de títulos/categorías, en orden:
  1. Las tablas de build_pwa_site.py (FONDOS, MOVIMIENTO, TONOS, NOTIF).
  2. TITULOS_NUEVOS: lotes diarios dic 2026 y nov 2026 que no están en esas tablas
     (títulos publicados por Mopri en el chat / lotes diarios).
  3. Derivación del nombre de archivo (último recurso).

Reglas:
  - Solo archivos reales; nada inventado.
  - Los 5 tonos especiales (destapar x3, apertura-de-tv x2) NO entran al catálogo:
    Mopri aún no decide si van a la página.
  - Los .webp de fondos/ son duplicados en otro formato de un .jpg limpio: se ignoran.
  - Los media-generation-*.jpg/.mp4 duplicados (mismo md5 que el limpio) se ignoran;
    los que no tienen equivalente limpio se publican con su nombre canónico
    (p. ej. media-generation-naturaleza-1-0-<uuid>.jpg -> naturaleza-1.jpg).
"""
import glob
import hashlib
import json
import os
import re
import subprocess
import sys

BASE = os.path.expanduser("~/workspace/goals/tokay-master-fondos-y-tonos")
SRC = os.path.join(BASE, "hidden_files")
DST = os.path.join(BASE, "pwa-site", "tokay")
BUILD_SCRIPT = os.path.join(SRC, "build_pwa_site.py")
BASE_URL = "https://aj054420-svg.github.io/angel-digital-studio/tokay/"
FECHA = "2026-12-06"

# Tonos que existen en disco pero NO van al catálogo (Mopri aún no decide).
EXCLUIR_TONOS = {
    "destapar.mp3", "destapar-burbujas.mp3", "destapar-fiesta.mp3",
    "apertura-de-tv.mp3", "apertura-de-tv-v2.mp3",
}

# (título, categoría) para los lotes que no están en las tablas de build_pwa_site.py.
TITULOS_NUEVOS = {
    # Fondos — lotes 27-30 nov 2026
    "animales-4-buho-nieve.jpg": ("Búho en la nieve", "Animales"),
    "animales-5-gato-negro.jpg": ("Gato negro", "Animales"),
    "invierno-2-tren-nocturno.jpg": ("Tren nocturno en la nieve", "Invierno"),
    "naturaleza-8-lago-amanecer.jpg": ("Lago al amanecer", "Naturaleza"),
    "oceano-3-tortuga-marina.jpg": ("Tortuga marina", "Océano"),
    "fantasia-1-bosque-hongos.jpg": ("Bosque de hongos", "Fantasía"),
    # Fondos — 1 dic 2026
    "invierno-3-aurora-lago.jpg": ("Aurora boreal sobre lago helado", "Invierno"),
    "ciudad-nocturna-2-mercado-faroles.jpg": ("Mercado nocturno con faroles", "Ciudad nocturna"),
    # Fondos — 2 dic 2026
    "animales-6-zorro-nieve.jpg": ("Zorro rojo en la nieve", "Animales"),
    "espacio-5-via-lactea-desierto.jpg": ("Vía Láctea sobre el desierto", "Espacio"),
    # Fondos — 3 dic 2026
    "mexico-1-pueblo-magico.jpg": ("Pueblo mágico al atardecer", "México"),
    "fantasia-3-cueva-cristal.jpg": ("Cueva de cristal luminosa", "Fantasía"),
    # Fondos — 4 dic 2026
    "naturaleza-9-cerezos-atardecer.jpg": ("Cerezos en flor al atardecer", "Naturaleza"),
    "oceano-4-ballena-azul.jpg": ("Ballena azul en el océano", "Océano"),
    # Fondos — 5 dic 2026
    "naturaleza-10-lavanda-atardecer.jpg": ("Campo de lavanda al atardecer", "Naturaleza"),
    "oceano-5-luna-llena.jpg": ("Luna llena sobre el océano", "Océano"),
    # Fondos — 6 dic 2026
    "naturaleza-11-tulipanes-amanecer.jpg": ("Campo de tulipanes al amanecer", "Naturaleza"),
    "animales-7-panda-bambu.jpg": ("Panda en el bosque de bambú", "Animales"),
    # Movimiento — 1 dic 2026
    "faro-tormenta.mp4": ("Faro en la tormenta", "Océano"),
    # Movimiento — 2 dic 2026
    "lluvia-lago-atardecer.mp4": ("Lluvia sobre el lago al atardecer", "Naturaleza"),
    # Movimiento — 3 dic 2026
    "niebla-montanas-amanecer.mp4": ("Niebla dorada sobre montañas al amanecer", "Montañas"),
    # Movimiento — 4 dic 2026
    "rio-cristalino.mp4": ("Río cristalino fluyendo", "Naturaleza"),
    # Movimiento — 5 dic 2026
    "amanecer-playa.mp4": ("Amanecer en la playa", "Playa"),
    # Movimiento — 6 dic 2026
    "delfines-atardecer.mp4": ("Delfines saltando al atardecer", "Océano"),
    # Movimiento — lotes 27-30 nov 2026
    "flores-floreciendo.mp4": ("Flores floreciendo", "Naturaleza"),
    "nieve-pueblo-navideno.mp4": ("Pueblo navideño con nieve", "Invierno"),
    "peces-koi.mp4": ("Peces koi", "Naturaleza"),
    # Tonos de llamada — lotes 27-30 nov 2026
    "electronica-13-constelacion.mp3": ("Constelación", "Electrónica"),
    "electronica-14-pulso-galactico.mp3": ("Pulso galáctico", "Electrónica"),
    "clasico-9-vals-de-las-luciernagas.mp3": ("Vals de las luciérnagas", "Clásico"),
    "naturaleza-5-amanecer-en-el-campo.mp3": ("Amanecer en el campo", "Naturaleza"),
    "naturaleza-6-rio-sereno.mp3": ("Río sereno", "Naturaleza"),
    "relajante-8-danza-de-las-nubes.mp3": ("Danza de las nubes", "Relajante"),
    # Tonos de llamada — 1 dic 2026
    "electronica-15-aurora-de-cristal.mp3": ("Aurora de cristal", "Electrónica"),
    "clasico-10-vals-de-medianoche.mp3": ("Vals de medianoche", "Clásico"),
    # Tonos de llamada — 2 dic 2026
    "electronica-16-pulso-de-medianoche.mp3": ("Pulso de medianoche", "Electrónica"),
    "divertido-9-marcha-de-los-pinguinos.mp3": ("Marcha de los pingüinos", "Divertido"),
    # Tonos de llamada — 3 dic 2026
    "electronica-17-neon-nocturno.mp3": ("Neón nocturno", "Electrónica"),
    "divertido-10-baile-de-las-luciernagas.mp3": ("Baile de las luciérnagas", "Divertido"),
    # Tonos de llamada — 4 dic 2026
    "relajante-9-lago-en-calma.mp3": ("Lago en calma", "Relajante"),
    "naturaleza-7-selva-amanecer.mp3": ("Selva al amanecer", "Naturaleza"),
    # Tonos de llamada — 5 dic 2026
    "clasico-11-vals-de-la-luna.mp3": ("Vals de la luna", "Clásico"),
    "electronica-18-pulso-estelar.mp3": ("Pulso estelar", "Electrónica"),
    # Tonos de llamada — 6 dic 2026
    "alarma-4-despertar-alegre.mp3": ("Despertar alegre", "Alarma"),
    "clasico-12-vals-de-las-mariposas.mp3": ("Vals de las mariposas", "Clásico"),
    # Notificaciones — lotes 27-30 nov 2026
    "notificaciones-27-campana-navidena.mp3": ("Campana navideña", "Notificaciones"),
    "notificaciones-28-brillo-de-estrella.mp3": ("Brillo de estrella", "Notificaciones"),
    "notificaciones-29-trineo-magico.mp3": ("Trineo mágico", "Notificaciones"),
    "notificaciones-30-copo-brillante.mp3": ("Copo brillante", "Notificaciones"),
    "notificaciones-31-arco-de-luz.mp3": ("Arco de luz", "Notificaciones"),
    "notificaciones-32-brisita-marina.mp3": ("Brisita marina", "Notificaciones"),
    # Notificaciones — 1 dic 2026
    "notificaciones-33-cascada-de-notas.mp3": ("Cascada de notas", "Notificaciones"),
    "notificaciones-34-susurro-de-hojas.mp3": ("Susurro de hojas", "Notificaciones"),
    # Notificaciones — 2 dic 2026
    "notificaciones-35-brillo-de-luna.mp3": ("Brillo de luna", "Notificaciones"),
    "notificaciones-36-aleteo-de-mariposa.mp3": ("Aleteo de mariposa", "Notificaciones"),
    # Notificaciones — 3 dic 2026
    "notificaciones-37-chispa-de-alegria.mp3": ("Chispa de alegría", "Notificaciones"),
    "notificaciones-38-nota-de-cristal.mp3": ("Nota de cristal", "Notificaciones"),
    # Notificaciones — 4 dic 2026
    "notificaciones-39-aurora-brillante.mp3": ("Aurora brillante", "Notificaciones"),
    "notificaciones-40-nota-de-luna.mp3": ("Nota de luna", "Notificaciones"),
    # Notificaciones — 5 dic 2026
    "notificaciones-41-campana-dorada.mp3": ("Campana dorada", "Notificaciones"),
    "notificaciones-42-susurro-de-estrella.mp3": ("Susurro de estrella", "Notificaciones"),
    # Notificaciones — 6 dic 2026
    "notificaciones-43-rayo-de-sol.mp3": ("Rayo de sol", "Notificaciones"),
    "notificaciones-44-susurro-del-viento.mp3": ("Susurro del viento", "Notificaciones"),
}

# Categoría por prefijo del nombre de archivo (último recurso).
CAT_POR_PREFIJO = {
    "animales": "Animales", "anime": "Anime", "autos": "Autos",
    "aventura": "Aventura", "cafe": "Café", "campo": "Campo",
    "ciudad": "Ciudad nocturna", "deportes": "Deportes",
    "desierto": "Desierto", "espacio": "Espacio", "fantasia": "Fantasía",
    "flores": "Flores", "futurista": "Futurista", "invierno": "Invierno",
    "mexico": "México", "minimalista": "Minimalista", "montanas": "Montañas",
    "musica": "Música", "naturaleza": "Naturaleza", "navidad": "Navidad",
    "neon": "Neón", "oceano": "Océano", "playa": "Playa", "selva": "Selva",
    "electronica": "Electrónica", "clasico": "Clásico",
    "divertido": "Divertido", "relajante": "Relajante", "alarma": "Alarma",
}


def parsear_tablas(path):
    """Extrae (archivo, título, categoría) de build_pwa_site.py."""
    texto = open(path, encoding="utf-8").read()
    tablas = {}
    for nombre in ("FONDOS", "MOVIMIENTO", "TONOS", "NOTIF"):
        m = re.search(rf"^{nombre} = \[(.*?)\n\]", texto, re.S | re.M)
        if not m:
            raise SystemExit(f"No se encontró la tabla {nombre} en {path}")
        entradas = {}
        for tup in re.findall(r'\("([^"]+)",\s*"([^"]+)"(?:,\s*"([^"]+)")?\)', m.group(1)):
            archivo, titulo, cat = tup
            entradas[archivo] = (titulo, cat if cat else "Notificaciones")
        tablas[nombre] = entradas
    return tablas


def md5(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def duracion(path):
    try:
        r = subprocess.run(
            ["ffprobe", "-v", "error", "-show_entries", "format=duration",
             "-of", "csv=p=0", path],
            capture_output=True, text=True, timeout=30)
        return round(float(r.stdout.strip()), 1)
    except Exception:
        return None


def titulo_desde_archivo(nombre):
    """Último recurso: humaniza el nombre de archivo."""
    base = re.sub(r"\.(jpg|mp4|mp3)$", "", nombre)
    partes = base.split("-")
    # Quita prefijo de categoría y número (p. ej. electronica-15-...).
    if len(partes) > 2 and partes[1].isdigit():
        partes = partes[2:]
    elif len(partes) > 1 and partes[0] in CAT_POR_PREFIJO:
        partes = partes[1:]
        if partes and partes[0].isdigit():
            partes = partes[1:]
    titulo = " ".join(p.capitalize() for p in partes if p)
    return titulo or base


def categoria_desde_archivo(nombre):
    prefijo = nombre.split("-")[0]
    if nombre == "templo-japones.jpg":
        return "Japón"
    if nombre == "volcan-atardecer.jpg":
        return "Naturaleza"
    return CAT_POR_PREFIJO.get(prefijo, "Tokay")


def main():
    tablas = parsear_tablas(BUILD_SCRIPT)
    titulos = {}
    for t in ("FONDOS", "MOVIMIENTO", "TONOS", "NOTIF"):
        titulos.update(tablas[t])
    titulos.update(TITULOS_NUEVOS)

    items = []
    advertencias = []

    # --- Fondos estáticos ---
    # Primero los .jpg con nombre limpio; luego los media-generation-* sin
    # equivalente limpio (nombre canónico = base sin el prefijo/uuid).
    canonicos = {}  # destino -> ruta origen
    for ruta in sorted(glob.glob(os.path.join(SRC, "fondos", "*.jpg"))):
        nombre = os.path.basename(ruta)
        if nombre.startswith("media-generation-"):
            continue
        canonicos[nombre] = ruta
    vistos_md5 = {md5(r): d for d, r in canonicos.items()}
    for ruta in sorted(glob.glob(os.path.join(SRC, "fondos", "media-generation-*.jpg"))):
        nombre = os.path.basename(ruta)
        m = re.match(r"media-generation-(.+)-0-[0-9a-f-]+\.jpg$", nombre)
        if not m:
            advertencias.append(f"media-generation sin patrón: {nombre}")
            continue
        destino = m.group(1) + ".jpg"
        if destino in canonicos:
            continue  # duplicado del limpio (mismo md5 verificado aparte)
        h = md5(ruta)
        if h in vistos_md5:
            continue
        canonicos[destino] = ruta
        vistos_md5[h] = destino
    for destino in sorted(canonicos):
        ruta = canonicos[destino]
        titulo, cat = titulos.get(destino, (None, None))
        if titulo is None:
            titulo = titulo_desde_archivo(destino)
            cat = categoria_desde_archivo(destino)
            advertencias.append(f"título derivado de archivo: {destino} -> {titulo}")
        items.append({
            "id": "fondo-" + re.sub(r"\.jpg$", "", destino),
            "nombre": titulo,
            "categoria": cat,
            "tipo": "fondo",
            "url": f"assets/fondos/{destino}",
            "miniatura": f"assets/fondos/{destino}",
            "tamano_bytes": os.path.getsize(ruta),
        })

    # --- Fondos con movimiento ---
    for ruta in sorted(glob.glob(os.path.join(SRC, "fondos-movimiento", "*.mp4"))):
        nombre = os.path.basename(ruta)
        if nombre.startswith("media-generation-"):
            continue  # duplicados md5 de los limpios
        base = re.sub(r"\.mp4$", "", nombre)
        miniatura = None
        cand = os.path.join(SRC, "fondos-movimiento", base + ".jpg")
        if os.path.exists(cand):
            miniatura = f"assets/movimiento/{base}.jpg"
        titulo, cat = titulos.get(nombre, (None, None))
        if titulo is None:
            titulo = titulo_desde_archivo(nombre)
            cat = categoria_desde_archivo(nombre)
            advertencias.append(f"título derivado de archivo: {nombre} -> {titulo}")
        items.append({
            "id": "mov-" + base,
            "nombre": titulo,
            "categoria": cat,
            "tipo": "movimiento",
            "url": f"assets/movimiento/{nombre}",
            "miniatura": miniatura,
            "tamano_bytes": os.path.getsize(ruta),
            "duracion_seg": duracion(ruta),
        })

    # --- Tonos ---
    for ruta in sorted(glob.glob(os.path.join(SRC, "tonos", "*.mp3"))):
        nombre = os.path.basename(ruta)
        if nombre in EXCLUIR_TONOS:
            continue
        es_notif = nombre.startswith("notificaciones-")
        tipo = "notificacion" if es_notif else "tono_llamada"
        titulo, cat = titulos.get(nombre, (None, None))
        if titulo is None:
            titulo = titulo_desde_archivo(nombre)
            cat = "Notificaciones" if es_notif else categoria_desde_archivo(nombre)
            advertencias.append(f"título derivado de archivo: {nombre} -> {titulo}")
        items.append({
            "id": ("notif-" if es_notif else "tono-") + re.sub(r"\.mp3$", "", nombre),
            "nombre": titulo,
            "categoria": cat,
            "tipo": tipo,
            "url": f"assets/tonos/{nombre}",
            "miniatura": None,
            "tamano_bytes": os.path.getsize(ruta),
            "duracion_seg": duracion(ruta),
        })

    orden_tipo = {"fondo": 0, "movimiento": 1, "tono_llamada": 2, "notificacion": 3}
    items.sort(key=lambda i: (orden_tipo[i["tipo"]], i["nombre"].lower()))

    totales = {
        "fondos": sum(1 for i in items if i["tipo"] == "fondo"),
        "movimiento": sum(1 for i in items if i["tipo"] == "movimiento"),
        "tonos_llamada": sum(1 for i in items if i["tipo"] == "tono_llamada"),
        "notificaciones": sum(1 for i in items if i["tipo"] == "notificacion"),
    }
    catalogo = {
        "version": 1,
        "actualizado": FECHA,
        "base_url": BASE_URL,
        "totales": totales,
        "items": items,
    }
    salida = os.path.join(DST, "catalog.json")
    with open(salida, "w", encoding="utf-8") as f:
        json.dump(catalogo, f, ensure_ascii=False, indent=2)
        f.write("\n")

    print(f"OK catalog.json: {salida}")
    print(f"OK totales: {totales} (total items: {len(items)})")
    for a in advertencias:
        print("AVISO:", a)

    # --- Diferencia para sincronizar con GitHub Pages ---
    pwa = {}
    for sub in ("fondos", "movimiento", "tonos"):
        d = os.path.join(DST, "assets", sub)
        pwa[sub] = set(os.listdir(d)) if os.path.isdir(d) else set()
    faltan = []
    for it in items:
        sub = it["url"].split("/")[1]
        nombre = it["url"].split("/")[-1]
        if nombre not in pwa[sub]:
            faltan.append(it["url"])
        if it.get("miniatura") and it["miniatura"] != it["url"]:
            mn = it["miniatura"].split("/")[-1]
            if mn not in pwa["movimiento"]:
                faltan.append(it["miniatura"])
    print(f"SYNC faltan {len(faltan)} archivos en GitHub Pages (sin contar catalog.json):")
    for u in sorted(set(faltan)):
        print("  SYNC", u)
    return 0


if __name__ == "__main__":
    sys.exit(main())
