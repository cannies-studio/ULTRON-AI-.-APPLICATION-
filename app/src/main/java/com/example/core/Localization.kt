package com.example.core

import androidx.compose.runtime.Immutable

val SUPPORTED_LANGUAGES = listOf(
    "English",
    "Telugu",
    "Hindi",
    "Tamil",
    "Kannada",
    "Malayalam",
    "Marathi",
    "Bengali"
)

@Immutable
data class UltronStrings(
    val tagline: String,
    val tabHome: String,
    val tabAi: String,
    val tabFocus: String,
    val tabTasks: String,
    val tabAwards: String,
    val tabPlans: String,
    val tabProfile: String,
    val heyGreeting: String,
    val tokensLeftLabel: String,
    val unlimitedLabel: String,
    val todaysTasks: String,
    val continueStudying: String,
    val recentActivity: String,
    val signInWithGoogle: String,
    val enterUltron: String,
    val stepLabel: String,
    val firstChatMessage: String
)

object UltronI18n {
    fun forLanguage(lang: String): UltronStrings = when (lang) {
        "Telugu" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "హోమ్",
            tabAi = "Ultron AI",
            tabFocus = "ఫోకస్",
            tabTasks = "పనులు",
            tabAwards = "అవార్డులు",
            tabPlans = "ప్లాన్లు",
            tabProfile = "ప్రొఫైల్",
            heyGreeting = "హాయ్",
            tokensLeftLabel = "మిగిలిన టోకెన్లు",
            unlimitedLabel = "అపరిమితం",
            todaysTasks = "నేటి పనులు",
            continueStudying = "చదువు కొనసాగించండి",
            recentActivity = "ఇటీవలి కార్యాచరణ",
            signInWithGoogle = "Google తో సైన్ ఇన్ చేయండి",
            enterUltron = "ULTRON లోకి ప్రవేశించండి",
            stepLabel = "దశ",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Hindi" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "होम",
            tabAi = "Ultron AI",
            tabFocus = "फ़ोकस",
            tabTasks = "कार्य",
            tabAwards = "पुरस्कार",
            tabPlans = "प्लान",
            tabProfile = "प्रोफ़ाइल",
            heyGreeting = "नमस्ते",
            tokensLeftLabel = "शेष टोकन",
            unlimitedLabel = "असीमित",
            todaysTasks = "आज के कार्य",
            continueStudying = "पढ़ाई जारी रखें",
            recentActivity = "हाल की गतिविधि",
            signInWithGoogle = "Google से साइन इन करें",
            enterUltron = "ULTRON में प्रवेश करें",
            stepLabel = "चरण",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Tamil" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "முகப்பு",
            tabAi = "Ultron AI",
            tabFocus = "கவனம்",
            tabTasks = "பணிகள்",
            tabAwards = "விருதுகள்",
            tabPlans = "திட்டங்கள்",
            tabProfile = "சுயவிவரம்",
            heyGreeting = "வணக்கம்",
            tokensLeftLabel = "மீதமுள்ள டோக்கன்கள்",
            unlimitedLabel = "வரம்பற்றது",
            todaysTasks = "இன்றைய பணிகள்",
            continueStudying = "படிப்பைத் தொடரவும்",
            recentActivity = "சமீபத்திய செயல்பாடு",
            signInWithGoogle = "Google மூலம் உள்நுழையவும்",
            enterUltron = "ULTRON இல் நுழையவும்",
            stepLabel = "படி",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Kannada" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "ಮುಖಪುಟ",
            tabAi = "Ultron AI",
            tabFocus = "ಫೋಕಸ್",
            tabTasks = "ಕಾರ್ಯಗಳು",
            tabAwards = "ಪ್ರಶಸ್ತಿಗಳು",
            tabPlans = "ಯೋಜನೆಗಳು",
            tabProfile = "ಪ್ರೊಫೈಲ್",
            heyGreeting = "ಹಲೋ",
            tokensLeftLabel = "ಉಳಿದ ಟೋಕನ್‌ಗಳು",
            unlimitedLabel = "ಅನಿಯಮಿತ",
            todaysTasks = "ಇಂದಿನ ಕಾರ್ಯಗಳು",
            continueStudying = "ಅಧ್ಯಯನ ಮುಂದುವರಿಸಿ",
            recentActivity = "ಇತ್ತೀಚಿನ ಚಟುವಟಿಕೆ",
            signInWithGoogle = "Google ನೊಂದಿಗೆ ಸೈನ್ ಇನ್ ಮಾಡಿ",
            enterUltron = "ULTRON ಪ್ರವೇಶಿಸಿ",
            stepLabel = "ಹಂತ",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Malayalam" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "ഹോം",
            tabAi = "Ultron AI",
            tabFocus = "ഫോക്കസ്",
            tabTasks = "ടാസ്കുകൾ",
            tabAwards = "അവാർഡുകൾ",
            tabPlans = "പ്ലാനുകൾ",
            tabProfile = "പ്രൊഫൈൽ",
            heyGreeting = "ഹായ്",
            tokensLeftLabel = "ബാക്കിയുള്ള ടോക്കണുകൾ",
            unlimitedLabel = "പരിധിയില്ലാത്തത്",
            todaysTasks = "ഇന്നത്തെ ടാസ്കുകൾ",
            continueStudying = "പഠനം തുടരുക",
            recentActivity = "സമീപകാല പ്രവർത്തനം",
            signInWithGoogle = "Google ഉപയോഗിച്ച് സൈൻ ഇൻ ചെയ്യുക",
            enterUltron = "ULTRON-ൽ പ്രവേശിക്കുക",
            stepLabel = "ഘട്ടം",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Marathi" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "होम",
            tabAi = "Ultron AI",
            tabFocus = "फोकस",
            tabTasks = "कामे",
            tabAwards = "पुरस्कार",
            tabPlans = "प्लॅन",
            tabProfile = "प्रोफाइल",
            heyGreeting = "नमस्कार",
            tokensLeftLabel = "शिल्लक टोकन",
            unlimitedLabel = "अमर्यादित",
            todaysTasks = "आजची कामे",
            continueStudying = "अभ्यास सुरू ठेवा",
            recentActivity = "अलीकडील क्रियाकलाप",
            signInWithGoogle = "Google ने साइन इन करा",
            enterUltron = "ULTRON मध्ये प्रवेश करा",
            stepLabel = "टप्पा",
            firstChatMessage = "Hi, I'm Ultron."
        )
        "Bengali" -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "হোম",
            tabAi = "Ultron AI",
            tabFocus = "ফোকাস",
            tabTasks = "কাজ",
            tabAwards = "পুরস্কার",
            tabPlans = "প্ল্যান",
            tabProfile = "প্রোফাইল",
            heyGreeting = "হ্যালো",
            tokensLeftLabel = "অবশিষ্ট টোকেন",
            unlimitedLabel = "অসীম",
            todaysTasks = "আজকের কাজ",
            continueStudying = "পড়াশোনা চালিয়ে যান",
            recentActivity = "সাম্প্রতিক কার্যকলাপ",
            signInWithGoogle = "Google দিয়ে সাইন ইন করুন",
            enterUltron = "ULTRON-এ প্রবেশ করুন",
            stepLabel = "ধাপ",
            firstChatMessage = "Hi, I'm Ultron."
        )
        else -> UltronStrings(
            tagline = "Study smarter. Go further.",
            tabHome = "Home",
            tabAi = "Ultron AI",
            tabFocus = "Focus",
            tabTasks = "Tasks",
            tabAwards = "Awards",
            tabPlans = "Plans",
            tabProfile = "Profile",
            heyGreeting = "Hey",
            tokensLeftLabel = "Tokens left",
            unlimitedLabel = "Unlimited",
            todaysTasks = "Today's Tasks",
            continueStudying = "Continue studying",
            recentActivity = "Recent activity",
            signInWithGoogle = "Sign in with Google",
            enterUltron = "Enter ULTRON",
            stepLabel = "Step",
            firstChatMessage = "Hi, I'm Ultron."
        )
    }
}
