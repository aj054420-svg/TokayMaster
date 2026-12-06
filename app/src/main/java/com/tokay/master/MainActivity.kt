package com.tokay.master

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.ImageView
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import java.io.File

/**
 * Pantalla principal: catálogo de Tokay Master.
 *
 * Pestañas: Fondos / Con movimiento / Tonos / Notificaciones.
 * El catálogo se baja de GitHub Pages (catalog.json); si no hay internet se
 * usa la copia guardada. Cada fondo/tono se baja solo al pedirlo.
 *
 * Sin AndroidX a propósito (igual que el proyecto Pixel Universal Remote):
 * solo widgets de la plataforma (GridView, ListView, Spinner).
 */
class MainActivity : Activity() {

    private lateinit var countsView: TextView
    private lateinit var statusView: TextView
    private lateinit var retryButton: Button
    private lateinit var categorySpinner: Spinner
    private lateinit var gridView: GridView
    private lateinit var listView: ListView
    private lateinit var tabFondos: Button
    private lateinit var tabMovimiento: Button
    private lateinit var tabTonos: Button
    private lateinit var tabNotif: Button

    private var catalog: Catalog? = null
    private var currentTab: Tipo = Tipo.FONDO
    private var currentCategory: String = ""
    private val thumbCache = HashMap<String, Bitmap>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        countsView = findViewById(R.id.header_counts)
        statusView = findViewById(R.id.status_text)
        retryButton = findViewById(R.id.btn_retry)
        categorySpinner = findViewById(R.id.category_spinner)
        gridView = findViewById(R.id.grid_view)
        listView = findViewById(R.id.list_view)
        tabFondos = findViewById(R.id.tab_fondos)
        tabMovimiento = findViewById(R.id.tab_movimiento)
        tabTonos = findViewById(R.id.tab_tonos)
        tabNotif = findViewById(R.id.tab_notif)

        tabFondos.setOnClickListener { switchTab(Tipo.FONDO) }
        tabMovimiento.setOnClickListener { switchTab(Tipo.MOVIMIENTO) }
        tabTonos.setOnClickListener { switchTab(Tipo.TONO_LLAMADA) }
        tabNotif.setOnClickListener { switchTab(Tipo.NOTIFICACION) }
        retryButton.setOnClickListener { loadCatalog() }

        categorySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?, view: View?, position: Int, id: Long
            ) {
                val cat = parent?.getItemAtPosition(position) as? String ?: return
                if (cat != currentCategory) {
                    currentCategory = cat
                    refreshList()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        gridView.setOnItemClickListener { _, _, position, _ ->
            (gridView.adapter as? CatalogGridAdapter)?.getItem(position)?.let { openDetail(it) }
        }
        listView.setOnItemClickListener { _, _, position, _ ->
            (listView.adapter as? ToneListAdapter)?.getItem(position)?.let { openDetail(it) }
        }

        loadCatalog()
    }

    private fun loadCatalog() {
        statusView.text = getString(R.string.loading_catalog)
        statusView.visibility = View.VISIBLE
        retryButton.visibility = View.GONE
        Thread {
            val loaded = CatalogRepository.load(this)
            runOnUiThread {
                if (loaded == null) {
                    statusView.text = getString(R.string.catalog_error)
                    retryButton.visibility = View.VISIBLE
                    return@runOnUiThread
                }
                catalog = loaded
                statusView.visibility = View.GONE
                countsView.text = getString(
                    R.string.counts_format,
                    loaded.fondos.size,
                    loaded.movimiento.size,
                    loaded.tonos.size + loaded.notificaciones.size
                )
                switchTab(Tipo.FONDO)
            }
        }.start()
    }

    private fun switchTab(tab: Tipo) {
        currentTab = tab
        currentCategory = ""
        tabFondos.isSelected = tab == Tipo.FONDO
        tabMovimiento.isSelected = tab == Tipo.MOVIMIENTO
        tabTonos.isSelected = tab == Tipo.TONO_LLAMADA
        tabNotif.isSelected = tab == Tipo.NOTIFICACION
        rebuildCategories()
        refreshList()
    }

    private fun itemsForTab(): List<CatalogItem> {
        val cat = catalog ?: return emptyList()
        return when (currentTab) {
            Tipo.FONDO -> cat.fondos
            Tipo.MOVIMIENTO -> cat.movimiento
            Tipo.TONO_LLAMADA -> cat.tonos
            Tipo.NOTIFICACION -> cat.notificaciones
        }
    }

    private fun rebuildCategories() {
        val cats = listOf(getString(R.string.all_categories)) +
            itemsForTab().map { it.categoria }.distinct().sorted()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, cats)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        categorySpinner.adapter = adapter
        categorySpinner.setSelection(0)
        currentCategory = cats[0]
    }

    private fun filteredItems(): List<CatalogItem> {
        val all = itemsForTab()
        val allLabel = getString(R.string.all_categories)
        if (currentCategory.isEmpty() || currentCategory == allLabel) return all
        return all.filter { it.categoria == currentCategory }
    }

    private fun refreshList() {
        val items = filteredItems()
        if (currentTab == Tipo.TONO_LLAMADA || currentTab == Tipo.NOTIFICACION) {
            gridView.visibility = View.GONE
            listView.visibility = View.VISIBLE
            listView.adapter = ToneListAdapter(items)
        } else {
            listView.visibility = View.GONE
            gridView.visibility = View.VISIBLE
            gridView.adapter = CatalogGridAdapter(items)
        }
        if (items.isEmpty()) {
            statusView.text = getString(R.string.empty_list)
            statusView.visibility = View.VISIBLE
        } else {
            statusView.visibility = View.GONE
        }
    }

    private fun openDetail(item: CatalogItem) {
        val intent = Intent(this, DetailActivity::class.java).apply {
            putExtra(DetailActivity.EXTRA_ID, item.id)
            putExtra(DetailActivity.EXTRA_NOMBRE, item.nombre)
            putExtra(DetailActivity.EXTRA_CATEGORIA, item.categoria)
            putExtra(DetailActivity.EXTRA_TIPO, item.tipo.name.lowercase())
            putExtra(DetailActivity.EXTRA_URL, item.url)
            putExtra(DetailActivity.EXTRA_MINIATURA, item.miniatura)
            putExtra(DetailActivity.EXTRA_TAMANO, item.tamanoBytes)
            item.duracionSeg?.let { putExtra(DetailActivity.EXTRA_DURACION, it) }
        }
        startActivity(intent)
    }

    // ---------- Adaptadores ----------

    /** Rejilla de fondos / fondos con movimiento. */
    inner class CatalogGridAdapter(private val items: List<CatalogItem>) : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): CatalogItem = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_catalog, parent, false)
            val item = items[position]
            val image = view.findViewById<ImageView>(R.id.item_image)
            val badge = view.findViewById<TextView>(R.id.item_video_badge)
            view.findViewById<TextView>(R.id.item_name).text = item.nombre
            view.findViewById<TextView>(R.id.item_category).text = item.categoria
            badge.visibility = if (item.tipo == Tipo.MOVIMIENTO) View.VISIBLE else View.GONE
            image.setImageBitmap(null)
            image.setTag(item.id)
            loadThumbnail(item, image)
            return view
        }

        /**
         * Miniatura: para fondos es la imagen misma; para videos, su .jpg si
         * existe, si no un fondo oscuro con el distintivo de video.
         * Se baja bajo demanda y queda en la caché de la app.
         */
        private fun loadThumbnail(item: CatalogItem, imageView: ImageView) {
            thumbCache[item.id]?.let {
                imageView.setImageBitmap(it)
                return
            }
            val thumbUrl = item.miniatura
            if (thumbUrl == null) {
                imageView.setBackgroundColor(0xFF1F1F2A.toInt())
                return
            }
            val thumbItem = item.copy(url = thumbUrl)
            Thread {
                val file = DownloadCache.getFile(this@MainActivity, thumbItem)
                val bmp = file?.let { decodeThumb(it) }
                runOnUiThread {
                    if (imageView.tag != item.id) return@runOnUiThread
                    if (bmp != null) {
                        thumbCache[item.id] = bmp
                        imageView.setImageBitmap(bmp)
                    }
                }
            }.start()
        }

        private fun decodeThumb(file: File): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 360) sample *= 2
            return BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    }

    /** Lista de tonos / notificaciones. */
    inner class ToneListAdapter(private val items: List<CatalogItem>) : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): CatalogItem = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_tono, parent, false)
            val item = items[position]
            view.findViewById<TextView>(R.id.tono_name).text = item.nombre
            view.findViewById<TextView>(R.id.tono_category).text = item.categoria
            view.findViewById<TextView>(R.id.tono_duration).text =
                item.duracionSeg?.let { formatDuration(it) } ?: ""
            return view
        }

        private fun formatDuration(seconds: Double): String {
            val total = seconds.toInt()
            return "${total / 60}:${String.format("%02d", total % 60)}"
        }
    }
}
