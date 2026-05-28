package com.womensafety.shield.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log
import android.os.Handler
import android.os.Looper

class WhatsAppAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "ACCESSIBILITY_DEBUG"
        private const val WHATSAPP_AUTOMATION = "WHATSAPP_AUTOMATION"
        
        private var lastProcessedTime = 0L
        private const val DEBOUNCE_TIME = 3000L // 3 seconds between clicks for same message
        
        private val SEND_BUTTON_IDS = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send",
            "com.whatsapp:id/send_button",
            "com.whatsapp.w4b:id/send_button",
            "com.whatsapp:id/fab",
            "com.whatsapp.w4b:id/fab"
        )
        
        private val SEND_DESCRIPTIONS = listOf(
            "Send", "Enviar", "Invia", "Envoyer", "Senden", "Отправить", 
            "发送", "送信", "भेजें", "পাঠান", "ပို့ပါ"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var isProcessing = false

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        
        if (packageName == "com.whatsapp" || packageName == "com.whatsapp.w4b") {
            Log.d(TAG, "Event: ${AccessibilityEvent.eventTypeToString(event.eventType)} from $packageName")

            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || 
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastProcessedTime < DEBOUNCE_TIME) {
                    return
                }

                // Start searching for the send button
                searchAndClickSend(packageName)
            }
        }
    }

    private fun searchAndClickSend(packageName: String) {
        if (isProcessing) return
        
        val rootNode = rootInActiveWindow ?: return
        
        // Try immediate search
        if (findAndClick(rootNode)) {
            finishAction()
            return
        }

        // If not found, retry after a short delay (WhatsApp might be loading)
        isProcessing = true
        handler.postDelayed({
            val retryRoot = rootInActiveWindow
            if (retryRoot != null && findAndClick(retryRoot)) {
                finishAction()
            } else {
                Log.w(WHATSAPP_AUTOMATION, "Send button not found after retry")
                isProcessing = false
            }
        }, 1500)
    }

    private fun findAndClick(node: AccessibilityNodeInfo): Boolean {
        // 1. Try search by Resource ID
        for (id in SEND_BUTTON_IDS) {
            val nodes = node.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) {
                for (foundNode in nodes) {
                    if (isNodeClickable(foundNode)) {
                        Log.i(WHATSAPP_AUTOMATION, "Found send button by ID: $id")
                        return performClick(foundNode)
                    }
                }
            }
        }

        // 2. Try search by Content Description
        for (desc in SEND_DESCRIPTIONS) {
            val nodes = node.findAccessibilityNodeInfosByText(desc)
            if (!nodes.isNullOrEmpty()) {
                for (foundNode in nodes) {
                    val contentDesc = foundNode.contentDescription?.toString()
                    if (contentDesc != null && contentDesc.contains(desc, ignoreCase = true)) {
                        if (isNodeClickable(foundNode)) {
                            Log.i(WHATSAPP_AUTOMATION, "Found send button by Description: $desc")
                            return performClick(foundNode)
                        }
                    }
                }
            }
        }

        // 3. Recursive traversal for clickable ImageButtons (last resort)
        return traverseAndFind(node)
    }

    private fun traverseAndFind(node: AccessibilityNodeInfo): Boolean {
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            
            // Check if this child matches send button characteristics
            if (isNodeClickable(child)) {
                val className = child.className?.toString() ?: ""
                val desc = child.contentDescription?.toString() ?: ""
                
                // Typical WhatsApp send button is an ImageButton or ImageView with a specific description
                if (className.contains("ImageButton") || className.contains("ImageView")) {
                    if (SEND_DESCRIPTIONS.any { desc.contains(it, ignoreCase = true) }) {
                        Log.i(WHATSAPP_AUTOMATION, "Found send button by Traversal: $desc ($className)")
                        return performClick(child)
                    }
                }
            }
            
            if (traverseAndFind(child)) return true
        }
        return false
    }

    private fun isNodeClickable(node: AccessibilityNodeInfo): Boolean {
        return node.isVisibleToUser && node.isEnabled && (node.isClickable || node.parent?.isClickable == true)
    }

    private fun performClick(node: AccessibilityNodeInfo): Boolean {
        return if (node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            node.parent?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        }
    }

    private fun finishAction() {
        lastProcessedTime = System.currentTimeMillis()
        isProcessing = false
        Log.i(WHATSAPP_AUTOMATION, "Successfully clicked Send button")
        
        // Go back after sending to return to the app
        handler.postDelayed({
            Log.d(WHATSAPP_AUTOMATION, "Performing back action to return to app")
            performGlobalAction(GLOBAL_ACTION_BACK)
            
            // Second back may be needed if WhatsApp is still on top
            handler.postDelayed({
                performGlobalAction(GLOBAL_ACTION_BACK)
            }, 1000)
        }, 1200)
    }

    override fun onInterrupt() {
        Log.e(TAG, "Accessibility Service Interrupted")
        isProcessing = false
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Accessibility Service Connected and Ready")
    }
}
