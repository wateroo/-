package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.SvgDecoder
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.DiscuzHttpClient
import com.example.data.remote.ForumSessionEngine
import com.example.data.repository.ForumRepository
import com.example.ui.EnshanApp
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val prefs = PreferencesRepository(applicationContext)
        val engine = ForumSessionEngine(applicationContext)
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .okHttpClient { DiscuzHttpClient.getImageHttpClient() }
                .components { add(SvgDecoder.Factory()) }
                .crossfade(true)
                .build(),
        )
        val repository = ForumRepository(db.forumDao(), prefs, engine)
        val viewModel = ViewModelProvider(
            this,
            MainViewModel.Factory(repository),
        )[MainViewModel::class.java]

        setContent {
            EnshanApp(viewModel = viewModel)
        }
    }
}
