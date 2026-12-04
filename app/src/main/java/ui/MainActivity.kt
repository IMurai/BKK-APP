package ui

import android.os.Bundle
import android.view.View
import android.util.Log
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import androidx.lifecycle.lifecycleScope
import com.raihaan.bkksmkn6.R
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {
    var currentListFragment: ListFragment<*>? = null

    fun updateTopBarVisibility() {
        val pager = findViewById<ViewPager2>(R.id.pager)
        val btnSearch = findViewById<ImageView>(R.id.btnSearch)
        val btnFilter = findViewById<ImageView>(R.id.btnFilter)
        btnSearch.isVisible = (pager.currentItem == 0)
        btnFilter.isVisible = currentListFragment?.hasFilters == true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // ambil view dari layout dengan findviewbyid
        val rootmain = findViewById<View>(R.id.rootMain)
        val appBar = findViewById<AppBarLayout>(R.id.appBar)
        val pager = findViewById<ViewPager2>(R.id.pager)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        val btnSearch = findViewById<ImageView>(R.id.btnSearch)
        val btnFilter = findViewById<ImageView>(R.id.btnFilter)

        val updateTopBarIcons = { position: Int ->
            btnSearch.isVisible = (position == 0)
            btnFilter.isVisible = currentListFragment?.hasFilters == true
        }

        updateTopBarIcons(pager.currentItem)

        btnSearch.setOnClickListener {
            currentListFragment?.toggleSearch()
        }

        btnFilter.setOnClickListener {
            currentListFragment?.showFilterPopup(it)
        }

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateTopBarIcons(position)
                if (position != 0) {
                    currentListFragment?.hideSearch()
                }
            }
        })

        // beri jarak diatas header sebesar tinggi status bar (jam , sinyal, baterai),
        // supaya logo tidak menabrak. latar header yang putih ikut sampai keatas
        ViewCompat.setOnApplyWindowInsetsListener(rootmain) {_, insets ->
            val atas = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            ).top
            appBar.updatePadding(top = atas)
            insets // dikembalikan apa adanya, jadi navigasi bawah mengatur jaraknya sendiri
        }

        // urutan menu nav bawah = urutan halaman
        val menuHalaman = listOf(R.id.nav_jobs, R.id.nav_news, R.id.nav_companies)

        pager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount() = menuHalaman.size
            override fun createFragment(position: Int): Fragment = when (position){
                0 -> JobsFragment()
                1 -> NewsFragment()
                else -> CompaniesFragment()
            }
        }

        pager.isUserInputEnabled = false // pindah halaman lewat navigasi bawah saja
        pager.offscreenPageLimit = menuHalaman.size

        bottomNav.setOnNavigationItemSelectedListener {item ->
            val index = menuHalaman.indexOf(item.itemId)
            if (index <0) return@setOnNavigationItemSelectedListener false
            pager.setCurrentItem(index, false)
            appBar.setExpanded(true, true) // header logo muncul
            true
        }
    }
}