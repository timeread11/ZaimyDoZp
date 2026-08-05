package com.codekon.zaimydozp

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.*
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.codekon.zaimydozp.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    
    // Main URL for loan offers catalog
    private val appCatalogUrl = "https://zaimydozp.codekon.com" // Main remote endpoint or fallback internal interactive catalog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWebView()
        setupListeners()
        registerNetworkCallback()

        checkConnectionAndLoad()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        with(binding.webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgentString + " RuStoreApp/ZaimyDoZp"
        }

        binding.webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                binding.progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url?)
                binding.progressBar.visibility = View.GONE
                binding.swipeRefresh.isRefreshing = false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    if (!NetworkUtils.isNetworkAvailable(this@MainActivity)) {
                        showOfflineScreen()
                    }
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                // Handle external loan applications, bank links, phone/telegram calls
                return if (url.startsWith("http://") || url.startsWith("https://")) {
                    false // Load inside WebView
                } else {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        startActivity(intent)
                        true
                    } catch (e: Exception) {
                        true
                    }
                }
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.progressBar.progress = newProgress
                } else {
                    binding.progressBar.visibility = View.GONE
                }
            }
        }
    }

    private fun setupListeners() {
        // Refresh Button in Offline Screen (as explicitly requested)
        binding.btnRefresh.setOnClickListener {
            performRefresh()
        }

        // Refresh Icon in Top Header
        binding.btnHeaderRefresh.setOnClickListener {
            performRefresh()
        }

        // Swipe down to refresh
        binding.swipeRefresh.setOnRefreshListener {
            performRefresh()
        }
    }

    private fun performRefresh() {
        binding.tvOfflineStatus.visibility = View.VISIBLE
        binding.tvOfflineStatus.text = getString(R.string.connecting)

        if (NetworkUtils.isNetworkAvailable(this)) {
            showOnlineScreen()
            if (binding.webView.url != null) {
                binding.webView.reload()
            } else {
                loadCatalogContent()
            }
            Toast.makeText(this, "Подключение восстановлено!", Toast.LENGTH_SHORT).show()
        } else {
            showOfflineScreen()
            binding.tvOfflineStatus.text = "Связь с интернетом отсутствует. Проверьте Wi-Fi или мобильные данные."
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun checkConnectionAndLoad() {
        if (NetworkUtils.isNetworkAvailable(this)) {
            showOnlineScreen()
            loadCatalogContent()
        } else {
            showOfflineScreen()
        }
    }

    private fun loadCatalogContent() {
        // Load the web app catalog or rich fallback content
        binding.webView.loadUrl(appCatalogUrl)
    }

    private fun showOfflineScreen() {
        binding.swipeRefresh.visibility = View.GONE
        binding.layoutOffline.visibility = View.VISIBLE
        binding.progressBar.visibility = View.GONE
    }

    private fun showOnlineScreen() {
        binding.layoutOffline.visibility = View.GONE
        binding.swipeRefresh.visibility = View.VISIBLE
    }

    private fun registerNetworkCallback() {
        try {
            connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val builder = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NETCAPABILITY_INTERNET)
            
            networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    runOnUiThread {
                        if (binding.layoutOffline.visibility == View.VISIBLE) {
                            showOnlineScreen()
                            if (binding.webView.url == null) {
                                loadCatalogContent()
                            } else {
                                binding.webView.reload()
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    runOnUiThread {
                        if (!NetworkUtils.isNetworkAvailable(this@MainActivity)) {
                            showOfflineScreen()
                        }
                    }
                }
            }

            connectivityManager?.registerNetworkCallback(builder.build(), networkCallback!!)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        networkCallback?.let {
            connectivityManager?.unregisterNetworkCallback(it)
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (binding.webView.canGoBack()) {
            binding.webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
