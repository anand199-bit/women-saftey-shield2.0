package com.womensafety.shield.util

import com.womensafety.shield.data.model.SafetyTip
import java.util.*

object SafetyTipProvider {

    fun getTips(language: String): List<SafetyTip> {
        return when (language) {
            "hi" -> getHindiTips()
            "bn" -> getBengaliTips()
            else -> getEnglishTips()
        }
    }

    fun getTipOfTheDay(language: String): SafetyTip {
        val tips = getTips(language)
        val calendar = Calendar.getInstance()
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        return tips[dayOfYear % tips.size]
    }

    private fun getEnglishTips(): List<SafetyTip> = listOf(
        SafetyTip(1, "Speed Dial", "Keep emergency contacts on speed dial for instant access.", "personal"),
        SafetyTip(2, "Live Location", "Always share your live location with trusted contacts when traveling at night.", "night"),
        SafetyTip(3, "Public Transit", "Sit near the driver or in a crowded area when using public transport at night.", "transport"),
        SafetyTip(4, "Cyber Safety", "Avoid sharing personal information or live locations on public social media profiles.", "cyber"),
        SafetyTip(5, "Emergency Kit", "Keep a small power bank and a whistle in your bag for emergencies.", "emergency"),
        SafetyTip(6, "Self Defense", "Trust your instincts. If a situation feels wrong, leave immediately.", "defense"),
        SafetyTip(7, "Fake Call", "Use the 'Fake Call' feature to gracefully exit uncomfortable situations.", "fake_call"),
        SafetyTip(8, "SOS Trigger", "Remember that pressing the power button 5 times can also trigger an SOS.", "sos"),
        SafetyTip(9, "Stay Alert", "Avoid using headphones when walking alone in isolated areas.", "personal"),
        SafetyTip(10, "Secure Cab", "Check the child lock and verify the driver's details before entering a cab.", "night")
    )

    private fun getHindiTips(): List<SafetyTip> = listOf(
        SafetyTip(1, "स्पीड डायल", "त्वरित पहुंच के लिए आपातकालीन संपर्कों को स्पीड डायल पर रखें।", "personal", "hi"),
        SafetyTip(2, "लाइव लोकेशन", "रात में यात्रा करते समय हमेशा विश्वसनीय संपर्कों के साथ अपनी लाइव लोकेशन साझा करें।", "night", "hi"),
        SafetyTip(3, "सार्वजनिक परिवहन", "रात में सार्वजनिक परिवहन का उपयोग करते समय ड्राइवर के पास या भीड़भाड़ वाले क्षेत्र में बैठें।", "transport", "hi"),
        SafetyTip(4, "साइबर सुरक्षा", "सार्वजनिक सोशल मीडिया प्रोफाइल पर व्यक्तिगत जानकारी या लाइव लोकेशन साझा करने से बचें।", "cyber", "hi"),
        SafetyTip(5, "आपातकालीन तैयारी", "आपात स्थिति के लिए अपने बैग में एक छोटा पावर बैंक और एक सीटी रखें।", "emergency", "hi"),
        SafetyTip(6, "आत्मरक्षा", "अपनी प्रवृत्ति पर भरोसा रखें। यदि स्थिति गलत लगती है, तो तुरंत वहां से निकल जाएं।", "defense", "hi"),
        SafetyTip(7, "नकली कॉल", "असहज स्थितियों से शालीनता से बाहर निकलने के लिए 'फेक कॉल' सुविधा का उपयोग करें।", "fake_call", "hi"),
        SafetyTip(8, "SOS ट्रिगर", "याद रखें कि पावर बटन को 5 बार दबाने से भी SOS ट्रिगर हो सकता है।", "sos", "hi"),
        SafetyTip(9, "सतर्क रहें", "सुनसान इलाकों में अकेले चलते समय हेडफोन के इस्तेमाल से बचें।", "personal", "hi"),
        SafetyTip(10, "सुरक्षित टैक्सी", "टैक्सी में प्रवेश करने से पहले चाइल्ड लॉक की जांच करें और ड्राइवर के विवरण को सत्यापित करें।", "night", "hi")
    )

    private fun getBengaliTips(): List<SafetyTip> = listOf(
        SafetyTip(1, "স্পিড ডায়াল", "তাত্ক্ষণিক অ্যাক্সেসের জন্য জরুরি পরিচিতিগুলিকে স্পিড ডায়ালে রাখুন।", "personal", "bn"),
        SafetyTip(2, "লাইভ লোকেশন", "রাতে ভ্রমণের সময় সর্বদা বিশ্বস্ত পরিচিতিদের সাথে আপনার লাইভ লোকেশন শেয়ার করুন।", "night", "bn"),
        SafetyTip(3, "জনসাধারণের পরিবহন", "রাতে গণপরিবহন ব্যবহার করার সময় চালকের কাছে বা জনাকীর্ণ এলাকায় বসুন।", "transport", "bn"),
        SafetyTip(4, "সাইবার নিরাপত্তা", "পাবলিক সোশ্যাল মিডিয়া প্রোফাইলে ব্যক্তিগত তথ্য বা লাইভ লোকেশন শেয়ার করা এড়িয়ে চলুন।", "cyber", "bn"),
        SafetyTip(5, "জরুরি কিট", "জরুরি অবস্থার জন্য আপনার ব্যাগে একটি ছোট পাওয়ার ব্যাংক এবং একটি শিস রাখুন।", "emergency", "bn"),
        SafetyTip(6, "আত্মরক্ষা", "আপনার সহজাত প্রবৃত্তির ওপর বিশ্বাস রাখুন। কোনো পরিস্থিতি যদি ঠিক মনে না হয়, সাথে সাথে চলে যান।", "defense", "bn"),
        SafetyTip(7, "ফেক কল", "অস্বস্তিকর পরিস্থিতি থেকে বেরিয়ে আসার জন্য 'ফেক কল' ফিচারটি ব্যবহার করুন।", "fake_call", "bn"),
        SafetyTip(8, "SOS ট্রিগার", "মনে রাখবেন পাওয়ার বাটন ৫ বার প্রেস করলেও SOS ট্রিগার হতে পারে।", "sos", "bn"),
        SafetyTip(9, "সতর্ক থাকুন", "নির্জন এলাকায় একা হাঁটার সময় হেডফোন ব্যবহার করা এড়িয়ে চলুন।", "personal", "bn"),
        SafetyTip(10, "নিরাপদ ক্যাব", "ক্যাবে ওঠার আগে চাইল্ড লক চেক করুন এবং চালকের পরিচয় যাচাই করে নিন।", "night", "bn")
    )
}
