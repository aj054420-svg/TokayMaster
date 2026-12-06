# Sincronización del catálogo completo a GitHub Pages

Fecha: 2026-12-06 — catálogo 64 fondos / 27 con movimiento / 104 tonos.

La PWA pública (https://aj054420-svg.github.io/angel-digital-studio/tokay/)
hoy sirve lo viejo: 40 fondos, 15 videos + 1 miniatura, 56 tonos.
La app Android lee `catalog.json` de esa misma URL, así que para que la app
vea el catálogo completo hay que subir los archivos de abajo al repositorio
`aj054420-svg/angel-digital-studio`, dentro de la carpeta `tokay/`.

**Total a subir: 93 archivos** (92 de contenido + `catalog.json`).

## 1. catalog.json (1 archivo — NUEVO)

Subir a la raíz de la PWA:

- `catalog.json` — generado el 2026-12-06 con
  `tokay-master-app/tools/generar_catalogo.py`
  (origen: `~/workspace/goals/tokay-master-fondos-y-tonos/pwa-site/tokay/catalog.json`).
  Queda en `https://aj054420-svg.github.io/angel-digital-studio/tokay/catalog.json`.

## 2. Fondos nuevos (24 archivos)

Origen: `~/workspace/goals/tokay-master-fondos-y-tonos/hidden_files/fondos/`
Destino: `tokay/assets/fondos/`

- animales-4-buho-nieve.jpg
- animales-5-gato-negro.jpg
- animales-6-zorro-nieve.jpg
- animales-7-panda-bambu.jpg
- campo-1-molino-atardecer.jpg
- ciudad-nocturna-1-callejon-neon.jpg
- ciudad-nocturna-2-mercado-faroles.jpg
- espacio-5-via-lactea-desierto.jpg
- fantasia-1-bosque-hongos.jpg
- fantasia-3-cueva-cristal.jpg
- invierno-1-pueblo-nevado.jpg
- invierno-2-tren-nocturno.jpg
- invierno-3-aurora-lago.jpg
- mexico-1-pueblo-magico.jpg
- montanas-1-cumbre.jpg
- musica-1-guitarra.jpg
- naturaleza-8-lago-amanecer.jpg
- naturaleza-9-cerezos-atardecer.jpg
- naturaleza-10-lavanda-atardecer.jpg
- naturaleza-11-tulipanes-amanecer.jpg
- oceano-3-tortuga-marina.jpg
- oceano-4-ballena-azul.jpg
- oceano-5-luna-llena.jpg
- selva-1-tucan.jpg

## 3. Fondos con movimiento nuevos (12 videos + 8 miniaturas = 20 archivos)

Origen: `~/workspace/goals/tokay-master-fondos-y-tonos/hidden_files/fondos-movimiento/`
Destino: `tokay/assets/movimiento/`

Videos:

- amanecer-playa.mp4
- burbujas-flotando.mp4
- delfines-atardecer.mp4
- faro-tormenta.mp4
- flores-floreciendo.mp4
- globos-aerostaticos.mp4
- lluvia-lago-atardecer.mp4
- mariposas-jardin.mp4
- niebla-montanas-amanecer.mp4
- nieve-pueblo-navideno.mp4
- peces-koi.mp4
- rio-cristalino.mp4

Miniaturas (.jpg del mismo nombre, para la vista previa en la app):

- amanecer-playa.jpg
- delfines-atardecer.jpg
- faro-tormenta.jpg
- globos-aerostaticos.jpg
- lluvia-lago-atardecer.jpg
- niebla-montanas-amanecer.jpg
- nieve-pueblo-navideno.jpg
- rio-cristalino.jpg

## 4. Tonos nuevos (48 archivos)

Origen: `~/workspace/goals/tokay-master-fondos-y-tonos/hidden_files/tonos/`
Destino: `tokay/assets/tonos/`

- alarma-4-despertar-alegre.mp3
- clasico-8-vals-de-invierno.mp3
- clasico-9-vals-de-las-luciernagas.mp3
- clasico-10-vals-de-medianoche.mp3
- clasico-11-vals-de-la-luna.mp3
- clasico-12-vals-de-las-mariposas.mp3
- divertido-8-danza-colibri.mp3
- divertido-9-marcha-de-los-pinguinos.mp3
- divertido-10-baile-de-las-luciernagas.mp3
- electronica-10-aurora-polar.mp3
- electronica-11-vuelo-nocturno.mp3
- electronica-12-pulso-neon.mp3
- electronica-13-constelacion.mp3
- electronica-14-pulso-galactico.mp3
- electronica-15-aurora-de-cristal.mp3
- electronica-16-pulso-de-medianoche.mp3
- electronica-17-neon-nocturno.mp3
- electronica-18-pulso-estelar.mp3
- naturaleza-5-amanecer-en-el-campo.mp3
- naturaleza-6-rio-sereno.mp3
- naturaleza-7-selva-amanecer.mp3
- notificaciones-21-campana-cristal.mp3
- notificaciones-22-gota-rocio.mp3
- notificaciones-23-colibri.mp3
- notificaciones-24-campana-plata.mp3
- notificaciones-25-copos-nieve.mp3
- notificaciones-26-luces-colores.mp3
- notificaciones-27-campana-navidena.mp3
- notificaciones-28-brillo-de-estrella.mp3
- notificaciones-29-trineo-magico.mp3
- notificaciones-30-copo-brillante.mp3
- notificaciones-31-arco-de-luz.mp3
- notificaciones-32-brisita-marina.mp3
- notificaciones-33-cascada-de-notas.mp3
- notificaciones-34-susurro-de-hojas.mp3
- notificaciones-35-brillo-de-luna.mp3
- notificaciones-36-aleteo-de-mariposa.mp3
- notificaciones-37-chispa-de-alegria.mp3
- notificaciones-38-nota-de-cristal.mp3
- notificaciones-39-aurora-brillante.mp3
- notificaciones-40-nota-de-luna.mp3
- notificaciones-41-campana-dorada.mp3
- notificaciones-42-susurro-de-estrella.mp3
- notificaciones-43-rayo-de-sol.mp3
- notificaciones-44-susurro-del-viento.mp3
- relajante-7-atardecer-lago.mp3
- relajante-8-danza-de-las-nubes.mp3
- relajante-9-lago-en-calma.mp3

## Notas

- Los 5 tonos especiales (`destapar.mp3`, `destapar-burbujas.mp3`,
  `destapar-fiesta.mp3`, `apertura-de-tv.mp3`, `apertura-de-tv-v2.mp3`)
  NO van en esta subida: Mopri aún no decide si entran al catálogo.
- Los archivos `media-generation-*` de `hidden_files/` son duplicados de los
  limpios (mismo contenido) o la fuente de los 10 fondos v1; no se suben
  con ese nombre.
- **Pendiente aparte (no bloquea la app):** las tablas de
  `hidden_files/build_pwa_site.py` (FONDOS 46, MOVIMIENTO 18, TONOS 42,
  NOTIF 26) están desactualizadas frente al contenido real (64/27/60/44).
  La página web de la PWA (`index.html`) seguirá mostrando lo viejo hasta
  que se actualicen esas tablas y se regenere el sitio. La app Android NO
  depende de `index.html`: lee solo `catalog.json`, así que funciona en
  cuanto los 93 archivos de arriba estén en GitHub Pages.
- Cada lote diario nuevo: correr `tools/generar_catalogo.py` para regenerar
  `catalog.json` y subir el nuevo `catalog.json` + los archivos nuevos
  (el script imprime la lista SYNC que falta).
