package com.example.collegeschedule.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.collegeschedule.AppContainer
import com.example.collegeschedule.CollegeApp

@Composable
fun appContainer(): AppContainer {
  return (LocalContext.current.applicationContext as CollegeApp).container
}

@Composable
inline fun <reified VM : ViewModel> appViewModel(
  crossinline create: (AppContainer) -> VM
): VM {
  val container = appContainer()
  return viewModel(
    factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T = create(container) as T
    }
  )
}
