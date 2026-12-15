package com.tokay.master

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.text.Editable
import android.text.TextWatcher
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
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
    private lateinit var tabInicio: TextView
    private lateinit var tabFondos: TextView
    private lateinit var tabMovimiento: TextView
    private lateinit var tabTonos: TextView
    private lateinit var tabNotif: TextView
    private lateinit var searchInput: EditText
    private lateinit var sectionTitle: TextView

    /** true = pestaña Inicio (Destacados); false = una de las 4 secciones. */
    private var isHome: Boolean = true
    private var searchQuery: String = ""
    /** IDs de los ítems más recientes del catálogo (etiqueta NUEVO). */
    private var newestIds: Set<String> = emptySet()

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
        tabInicio = findViewById(R.id.tab_inicio)
        tabFondos = findViewById(R.id.tab_fondos)
        tabMovimiento = findViewById(R.id.tab_movimiento)
        tabTonos = findViewById(R.id.tab_tonos)
        tabNotif = findViewById(R.id.tab_notif)
        searchInput = findViewById(R.id.search_input)
        sectionTitle = findViewById(R.id.section_title)

        tabInicio.setOnClickListener { switchHome() }
        tabFondos.setOnClickListener { switchTab(Tipo.FONDO) }
        tabMovimiento.setOnClickListener { switchTab(Tipo.MOVIMIENTO) }
        tabTonos.setOnClickListener { switchTab(Tipo.TONO_LLAMADA) }
        tabNotif.setOnClickListener { switchTab(Tipo.NOTIFICACION) }
        retryButton.setOnClickListener { loadCatalog() }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString()?.trim()?.lowercase() ?: ""
                refreshList()
            }
        })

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
                // Los ítems se agregan al final del catálogo: los últimos
                // son los más recientes y llevan la etiqueta NUEVO.
                newestIds = loaded.items.takeLast(NEWEST_COUNT).map { it.id }.toSet()
                switchHome()
            }
        }.start()
    }

    private fun switchHome() {
        isHome = true
        updateNavSelection()
        sectionTitle.text = getString(R.string.section_destacados)
        categorySpinner.visibility = View.GONE
        refreshList()
    }

    private fun switchTab(tab: Tipo) {
        isHome = false
        currentTab = tab
        currentCategory = ""
        updateNavSelection()
        sectionTitle.text = getString(
            when (tab) {
                Tipo.FONDO -> R.string.tab_fondos
                Tipo.MOVIMIENTO -> R.string.tab_movimiento
                Tipo.TONO_LLAMADA -> R.string.tab_tonos
                Tipo.NOTIFICACION -> R.string.tab_notif
            }
        )
        categorySpinner.visibility = View.VISIBLE
        rebuildCategories()
        refreshList()
    }

    private fun updateNavSelection() {
        tabInicio.isSelected = isHome
        tabFondos.isSelected = !isHome && currentTab == Tipo.FONDO
        tabMovimiento.isSelected = !isHome && currentTab == Tipo.MOVIMIENTO
        tabTonos.isSelected = !isHome && currentTab == Tipo.TONO_LLAMADA
        tabNotif.isSelected = !isHome && currentTab == Tipo.NOTIFICACION
    }

    private fun itemsForTab(): List<CatalogItem> {
        val cat = catalog ?: return emptyList()
        if (isHome) {
            // Destacados: lo más reciente en fondos y movimiento.
            return cat.items
                .filter { it.tipo == Tipo.FONDO || it.tipo == Tipo.MOVIMIENTO }
                .takeLast(DESTACADOS_COUNT)
                .reversed()
        }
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
        val adapter = ArrayAdapter(this, R.layout.spinner_item, cats)
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
        categorySpinner.adapter = adapter
        categorySpinner.setSelection(0)
        currentCategory = cats[0]
    }

    private fun filteredItems(): List<CatalogItem> {
        var result = itemsForTab()
        val allLabel = getString(R.string.all_categories)
        if (!isHome && currentCategory.isNotEmpty() && currentCategory != allLabel) {
            result = result.filter { it.categoria == currentCategory }
        }
        if (searchQuery.isNotEmpty()) {
            // En Inicio la búsqueda abarca todo el catálogo visual;
            // en una sección, solo esa sección.
            val base = if (isHome) {
                (catalog?.items ?: emptyList())
                    .filter { it.tipo == Tipo.FONDO || it.tipo == Tipo.MOVIMIENTO }
            } else result
            result = base.filter {
                it.nombre.lowercase().contains(searchQuery) ||
                    it.categoria.lowercase().contains(searchQuery)
            }
        }
        return result
    }

    private fun refreshList() {
        val items = filteredItems()
        if (!isHome && (currentTab == Tipo.TONO_LLAMADA || currentTab == Tipo.NOTIFICACION)) {
            gridView.visibility = View.GONE
            listView.visibility = View.VISIBLE
            listView.adapter = ToneListAdapter(items)
        } else {
            listView.visibility = View.GONE
            gridView.visibility = View.VISIBLE
            gridView.adapter = CatalogGridAdapter(items)
        }
        if (items.isEmpty()) {
            statusView.text = getString(
                if (searchQuery.isNotEmpty()) R.string.search_empty else R.string.empty_list
            )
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
            view.findViewById<TextView>(R.id.item_new_badge).visibility =
                if (item.id in newestIds) View.VISIBLE else View.GONE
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
                imageView.setBackgroundColor(0xFF261218.toInt())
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

    companion object {
        /** Cuántos ítems recientes llevan la etiqueta NUEVO. */
        private const val NEWEST_COUNT = 14
        /** Cuántos destacados se muestran en Inicio. */
        private const val DESTACADOS_COUNT = 12
    }
}
