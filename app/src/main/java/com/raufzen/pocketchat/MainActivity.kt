package com.raufzen.pocketchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.raufzen.pocketchat.data.ChatStore
import com.raufzen.pocketchat.ui.AppRoot
import com.raufzen.pocketchat.ui.PocketTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChatStore.init(applicationContext)
        setContent {
            PocketTheme {
                AppRoot()
            }
        }
    }
}
