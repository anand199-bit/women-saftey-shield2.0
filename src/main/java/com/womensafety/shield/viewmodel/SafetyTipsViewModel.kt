package com.womensafety.shield.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.womensafety.shield.data.model.SafetyTip
import com.womensafety.shield.util.SafetyTipProvider
import com.womensafety.shield.data.preferences.PreferencesManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class SafetyTipsViewModel(application: Application) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "SAFETY_TIPS"
    }
    
    private val preferencesManager = PreferencesManager(application)
    private val _tips = MutableStateFlow<List<SafetyTip>>(emptyList())
    val tips: StateFlow<List<SafetyTip>> = _tips.asStateFlow()
    
    private val _tipOfTheDay = MutableStateFlow<SafetyTip?>(null)
    val tipOfTheDay: StateFlow<SafetyTip?> = _tipOfTheDay.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    init {
        loadTips()
    }

    fun loadTips() {
        val language = runBlocking { preferencesManager.selectedLanguage.first() }
        val allTips = SafetyTipProvider.getTips(language)
        _tips.value = allTips
        val dailyTip = SafetyTipProvider.getTipOfTheDay(language)
        _tipOfTheDay.value = dailyTip
        Log.d(TAG, "DAILY_TIP: Loaded tip of the day: ${dailyTip.title}")
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        Log.d(TAG, "TIP_SEARCH: Searching for: $query")
        filterTips()
    }

    fun onCategorySelected(category: String?) {
        _selectedCategory.value = category
        Log.d(TAG, "SAFETY_TIPS: Category selected: $category")
        filterTips()
    }

    private fun filterTips() {
        val language = runBlocking { preferencesManager.selectedLanguage.first() }
        var filteredList = SafetyTipProvider.getTips(language)
        
        if (_searchQuery.value.isNotEmpty()) {
            filteredList = filteredList.filter { 
                it.title.contains(_searchQuery.value, ignoreCase = true) || 
                it.content.contains(_searchQuery.value, ignoreCase = true) 
            }
        }
        
        if (_selectedCategory.value != null) {
            filteredList = filteredList.filter { it.category == _selectedCategory.value }
        }
        
        _tips.value = filteredList
    }
}
