package ui

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.raihaan.bkksmkn6.R
import data.Berita
import data.Lowongan
import data.Perusahaan
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textfield.TextInputEditText

/**
 * Kerangka satu tab: kolom cari, daftar, tarik-untuk-menyegarkan,
 * muat halaman berikutnya saat digulir, dan tampilan error.
 */

abstract class ListFragment<T> : Fragment(R.layout.fragment_list) {
    abstract val vm: PagedViewModel<T>
    abstract fun createAdapter(): ListAdapter<T, *>

    @get:StringRes
    abstract val searchHint: Int
    open val tipeFilter: List<String> = emptyList()
    open val cityFilter: List<String> = emptyList()
    val hasFilters: Boolean get() = tipeFilter.isNotEmpty() || cityFilter.isNotEmpty()

    override fun onResume() {
        super.onResume()
        (activity as? MainActivity)?.currentListFragment = this
        (activity as? MainActivity)?.updateTopBarVisibility()
    }

    override fun onPause() {
        super.onPause()
        if ((activity as? MainActivity)?.currentListFragment == this) {
            (activity as? MainActivity)?.currentListFragment = null
        }
    }

    fun toggleSearch() {
        val searchLayout = view?.findViewById<TextInputLayout>(R.id.searchLayout) ?: return
        val etSearch = view?.findViewById<TextInputEditText>(R.id.etSearch)
        if (searchLayout.isVisible) {
            searchLayout.isVisible = false
            etSearch?.let {
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(it.windowToken, 0)
            }
        } else {
            searchLayout.isVisible = true
            etSearch?.requestFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(etSearch, 0)
        }
    }

    fun hideSearch() {
        val searchLayout = view?.findViewById<TextInputLayout>(R.id.searchLayout) ?: return
        val etSearch = view?.findViewById<TextInputEditText>(R.id.etSearch)
        searchLayout.isVisible = false
        etSearch?.let {
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(it.windowToken, 0)
        }
    }

    fun showFilterPopup(anchor: View? = null) {
        if (!hasFilters) return
        val dialog = BottomSheetDialog(requireContext())
        val dialogView = layoutInflater.inflate(R.layout.dialog_filter, view as? android.view.ViewGroup, false)
        dialog.setContentView(dialogView)

        val layoutSection1 = dialogView.findViewById<View>(R.id.layoutSection1)
        val tvTitle1 = dialogView.findViewById<TextView>(R.id.tvTitle1)
        val chipGroup1 = dialogView.findViewById<ChipGroup>(R.id.chipGroup1)

        val layoutSection2 = dialogView.findViewById<View>(R.id.layoutSection2)
        val tvTitle2 = dialogView.findViewById<TextView>(R.id.tvTitle2)
        val chipGroup2 = dialogView.findViewById<ChipGroup>(R.id.chipGroup2)

        val btnClose = dialogView.findViewById<View>(R.id.btnClose)
        val btnApply = dialogView.findViewById<Button>(R.id.btnApply)

        var selectedType: String? = vm.type
        var selectedCity: String? = vm.city

        if (tipeFilter.isNotEmpty()) {
            layoutSection1.isVisible = true
            tvTitle1.text = "Tipe Pekerjaan"
            tipeFilter.forEachIndexed { index, nama ->
                val chip = layoutInflater.inflate(R.layout.item_chip, chipGroup1, false) as Chip
                chip.id = View.generateViewId()
                chip.text = nama
                chipGroup1.addView(chip)
                val aktif = if (selectedType == null) index == 0 else selectedType == nama
                if (aktif) {
                    chipGroup1.check(chip.id)
                }
            }
            chipGroup1.setOnCheckedStateChangeListener { group, ids ->
                val id = ids.firstOrNull()
                if (id != null) {
                    val nama = group.findViewById<Chip>(id)?.text?.toString()
                    selectedType = if (nama == tipeFilter.first()) null else nama
                }
            }
        } else {
            layoutSection1.isVisible = false
        }

        if (cityFilter.isNotEmpty()) {
            layoutSection2.isVisible = true
            tvTitle2.text = "Kota"
            cityFilter.forEachIndexed { index, nama ->
                val chip = layoutInflater.inflate(R.layout.item_chip, chipGroup2, false) as Chip
                chip.id = View.generateViewId()
                chip.text = nama
                chipGroup2.addView(chip)
                val aktif = if (selectedCity == null) index == 0 else selectedCity == nama
                if (aktif) {
                    chipGroup2.check(chip.id)
                }
            }
            chipGroup2.setOnCheckedStateChangeListener { group, ids ->
                val id = ids.firstOrNull()
                if (id != null) {
                    val nama = group.findViewById<Chip>(id)?.text?.toString()
                    selectedCity = if (nama == cityFilter.first()) null else nama
                }
            }
        } else {
            layoutSection2.isVisible = false
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        btnApply.setOnClickListener {
            var changed = false
            if (selectedType != vm.type) {
                vm.type = selectedType
                changed = true
            }
            if (selectedCity != vm.city) {
                vm.city = selectedCity
                changed = true
            }
            if (changed) {
                vm.refresh(clear = true)
            }
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val searchLayout = view.findViewById<TextInputLayout>(R.id.searchLayout)
        val etSearch = view.findViewById<TextInputEditText>(R.id.etSearch)
        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)
        val recycler = view.findViewById<RecyclerView>(R.id.recycler)
        val stateView = view.findViewById<View>(R.id.stateView)
        val tvState = view.findViewById<TextView>(R.id.tvState)
        val btnRetry = view.findViewById<Button>(R.id.btnRetry)
        val progressMore = view.findViewById<LinearProgressIndicator>(R.id.progressMore)

        val adapter = createAdapter()

        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        // pencarian
        searchLayout.hint = getString(searchHint)
        etSearch.setText(vm.query)
        etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                vm.query = v.text?.toString()
                vm.refresh(clear = true)
                val imm =
                    requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(v.windowToken, 0)
            } else false
        }
        etSearch.doAfterTextChanged { text ->
            if (text.isNullOrBlank() && !vm.query.isNullOrBlank()) {
                vm.query = null
                vm.refresh(clear = true)
            }
        }

        // tarik untuk refresh
        swipe.setColorSchemeResources(R.color.bkk_blue, R.color.bkk_orange)
        swipe.setOnRefreshListener { vm.refresh() }
        swipe.setOnChildScrollUpCallback { _, _ -> recycler.canScrollVertically(-1) }
        btnRetry.setOnClickListener { vm.refresh() }

        // gulir kebawah > muat halaman berikutnya
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val lm = rv.layoutManager as LinearLayoutManager
                if (lm.findLastVisibleItemPosition() >= lm.itemCount - 3) vm.loadMore()
            }
        })

        fun render() {
            val kosong = vm.items.value.isNullOrEmpty()
            val memuat = vm.loading.value == true
            val error = vm.error.value
            stateView.isVisible = kosong && !memuat
            tvState.text = error ?: getString(R.string.data_kosong)
            btnRetry.isVisible = error != null
        }

        vm.loadInitial()

        vm.items.observe(viewLifecycleOwner) {
            adapter.submitList(it)
            render()
        }

        vm.loading.observe(viewLifecycleOwner) {
            swipe.isRefreshing = it
            render()
        }

        vm.loadingMore.observe(viewLifecycleOwner) {
            progressMore.isVisible = it
        }

        vm.error.observe(viewLifecycleOwner) { pesan ->
            render()
            // kalau daftar sudah ada isinya, cukup tampillkan pesan singkat
            if (pesan != null && !vm.items.value.isNullOrEmpty()) {
                Toast.makeText(requireContext(), pesan, Toast.LENGTH_SHORT).show()
                vm.clearError()
            }
        }
    }
}

class JobsFragment : ListFragment<Lowongan>() {
    override val vm by viewModels<JobsViewModel>()
    override val searchHint = R.string.cari_lowongan
    override val tipeFilter = listOf("Semua", "Penuh Waktu", "Kontrak", "Magang", "Paruh Waktu")
    override val cityFilter = listOf("Semua", "Surakarta", "Solo", "Karanganyar", "Sukoharjo", "Boyolali", "Wonogiri", "Sragen", "Klaten", "Jakarta", "Yogyakarta", "Semarang")
    override fun createAdapter() = LowonganAdapter {
        DetailActivity.open(requireContext(), DetailActivity.TYPE_JOB, it.id)
    }
}

class NewsFragment : ListFragment<Berita>() {
    override val vm by viewModels< NewsViewModel>()
    override val searchHint = R.string.cari_berita
    override fun createAdapter() = BeritaAdapter {
        DetailActivity.open(requireContext(), DetailActivity.TYPE_NEWS, it.id)
    }

}

class CompaniesFragment : ListFragment<Perusahaan>() {
    override val vm by viewModels<CompaniesViewModel>()
    override val searchHint = R.string.cari_perusahaan
    override val cityFilter = listOf("Semua", "Surakarta", "Solo", "Karanganyar", "Sukoharjo", "Boyolali", "Wonogiri", "Sragen", "Klaten", "Jakarta", "Yogyakarta", "Semarang")
    override fun createAdapter() = PerusahaanAdapter {
        DetailActivity.open(requireContext(), DetailActivity.TYPE_COMPANY, it.id)
    }
}
