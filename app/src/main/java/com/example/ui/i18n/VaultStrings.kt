package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

data class VaultStrings(
    val isArabic: Boolean,
    val appName: String,
    val offlineBadge: String,
    // Welcome
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val welcomePrivacyNote: String,
    val pickExportFolder: String,
    val pickZipFile: String,
    val zipSupportHint: String,
    val continueToHome: String,
    val reindexButton: String,
    val resumeIndexButton: String,
    val cancelButton: String,
    val indexingInProgress: String,
    val phaseScanning: String,
    val phaseZipReading: String,
    val phaseMedia: String,
    val phaseHtml: String,
    val phaseMessages: String,
    val phaseDone: String,
    val phaseCancelled: String,
    val phaseError: String,
    val lowStorageError: String,
    val indexingFailedBanner: String,
    val indexingFinishedBanner: String,
    val indexedFilesLabel: String,
    val lastIndexedLabel: String,
    val neverIndexed: String,
    // Nav / Home
    val navHome: String,
    val navMessages: String,
    val navGallery: String,
    val navActivity: String,
    val navSettings: String,
    val sectionProfile: String,
    val sectionProfileDesc: String,
    val sectionFollowers: String,
    val sectionFollowersDesc: String,
    val sectionMessages: String,
    val sectionMessagesDesc: String,
    val sectionGallery: String,
    val sectionGalleryDesc: String,
    val sectionActivity: String,
    val sectionActivityDesc: String,
    val sectionSaved: String,
    val sectionSavedDesc: String,
    val sectionSearch: String,
    val sectionSearchDesc: String,
    val sectionDiagnostics: String,
    val sectionDiagnosticsDesc: String,
    val sectionSettings: String,
    val totalArchiveLabel: String,
    val quickExploreTitle: String,
    // Profile
    val profileUsername: String,
    val profileDisplayName: String,
    val profileBio: String,
    val profileEmail: String,
    val profilePhone: String,
    val profileCreated: String,
    val profileGender: String,
    val profilePrivacy: String,
    val followersCount: String,
    val followingCount: String,
    val openInInstagram: String,
    val followBack: String,
    val noProfileFound: String,
    // Followers
    val filterAll: String,
    val filterFollowers: String,
    val filterFans: String,
    val filterNotFollowingBack: String,
    val filterFollowing: String,
    val filterCloseFriends: String,
    val filterPending: String,
    val filterRecentRequests: String,
    val filterUnfollowed: String,
    val filterRestricted: String,
    val filterBlocked: String,
    val searchHint: String,
    val noResults: String,
    // Messages
    val messagesTabAll: String,
    val messagesTabInbox: String,
    val messagesTabRequests: String,
    val messagesTabBroadcast: String,
    val messagesTabAi: String,
    val mediaOnlyFilter: String,
    val searchInChat: String,
    val messageCountSuffix: String,
    val sharedPostLabel: String,
    val openPostLink: String,
    val audioAttachment: String,
    val extensionlessAudioBadge: String,
    val extensionlessPhotoBadge: String,
    val stickerAttachment: String,
    val videoAttachment: String,
    val photoAttachment: String,
    val youLabel: String,
    val jumpToBottom: String,
    // Gallery
    val tabAll: String,
    val tabPhotos: String,
    val tabVideos: String,
    val tabAudio: String,
    val tabStories: String,
    val tabPosts: String,
    val tabStickers: String,
    val sourceAll: String,
    val sourceMessages: String,
    val sourceMessageShared: String,
    val sourceStories: String,
    val sourcePosts: String,
    val sourceReposts: String,
    val sourceOther: String,
    val sortNewest: String,
    val sortOldest: String,
    val sortLargest: String,
    val saveExportMedia: String,
    val mediaSavedSuccess: String,
    val mediaSaveFailed: String,
    val loadMore: String,
    val showingOfFormat: String,
    // Activity
    val actAll: String,
    val actSavedPosts: String,
    val actSavedMusic: String,
    val actLikes: String,
    val actComments: String,
    val actStoryViews: String,
    val actStoryLikes: String,
    val actStoryPolls: String,
    val actStoryQuestions: String,
    val actStoryQuizzes: String,
    val actStoryReactions: String,
    val actSearches: String,
    val actLinks: String,
    val actProfileChanges: String,
    val actLogins: String,
    val actAds: String,
    val actAdvertisers: String,
    val actNotes: String,
    val actReposts: String,
    val actInsights: String,
    val actOther: String,
    // Search
    val globalSearchTitle: String,
    val globalSearchHint: String,
    val groupFollowers: String,
    val groupThreads: String,
    val groupMessages: String,
    val groupActivities: String,
    val groupMedia: String,
    // Diagnostics
    val diagnosticsTitle: String,
    val htmlCoverageTitle: String,
    val htmlFoundLabel: String,
    val htmlProcessedLabel: String,
    val totalDiscoveredLabel: String,
    val totalLoggedLabel: String,
    val coverageMatched: String,
    val coverageGapPrefix: String,
    val exportDiagnosticsJson: String,
    val statusOk: String,
    val statusEmpty: String,
    val statusError: String,
    val statusOther: String,
    val diagnosticsExported: String,
    val extensionlessAudioLabel: String,
    val extensionlessPhotoLabel: String,
    val stickersCountLabel: String,
    val mediaCountLabel: String,
    val errorsCountLabel: String,
    val itemsLabel: String,
    // Settings
    val settingsTitle: String,
    val languageLabel: String,
    val arabicLabel: String,
    val englishLabel: String,
    val themeLabel: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val myNamesTitle: String,
    val myNamesDesc: String,
    val addNameHint: String,
    val addButton: String,
    val reapplyNames: String,
    val namesAppliedToast: String,
    val exportFolderTitle: String,
    val changeFolder: String,
    val sourceTypeZip: String,
    val sourceTypeFolder: String,
    val dataActionsTitle: String,
    val deleteIndexTitle: String,
    val deleteIndexDesc: String,
    val deleteIndexConfirmTitle: String,
    val deleteIndexConfirmBody: String,
    val deleteConfirmBtn: String,
    val exportIndexJson: String,
    val indexExported: String,
    val exportFailed: String,
    val backLabel: String,
    val closeLabel: String,
    val activeIndexingShortcut: String
) {
    /**
     * Returns a unique, human-readable localized label for every ActivityParser category key.
     */
    fun activityCategoryLabel(category: String): String = if (isArabic) {
        when (category) {
            "all" -> "الكل"
            "saved_post" -> "منشورات محفوظة"
            "saved_music" -> "موسيقى محفوظة"
            "like" -> "إعجابات المنشورات"
            "like_comment" -> "إعجابات التعليقات"
            "comment" -> "التعليقات"
            "story_view" -> "مشاهدات القصص"
            "story_like" -> "إعجابات القصص"
            "story_poll" -> "تصويتات القصص"
            "story_question" -> "أسئلة القصص"
            "story_quiz" -> "اختبارات القصص"
            "story_emoji" -> "ردود إيموجي"
            "story_slider" -> "شريط الإيموجي"
            "story_sticker" -> "ملصقات تفاعلية"
            "story_other" -> "تفاعلات قصص أخرى"
            "search_profile" -> "بحث عن حسابات"
            "search_word" -> "بحث بالكلمات"
            "search_recent" -> "بحث حديث"
            "link_history" -> "سجل الروابط"
            "login" -> "تسجيلات الدخول"
            "logout" -> "تسجيلات الخروج"
            "profile_activity" -> "نشاط الملف الشخصي"
            "profile_change" -> "تعديلات الملف"
            "privacy_change" -> "تغييرات الخصوصية"
            "status_change" -> "تغييرات الحالة"
            "location" -> "آخر موقع معروف"
            "signup" -> "تفاصيل التسجيل"
            "security" -> "الأمان والحماية"
            "note" -> "الملاحظات"
            "note_interaction" -> "تفاعلات الملاحظات"
            "friend_map" -> "خريطة الأصدقاء"
            "personal_info" -> "معلومات شخصية"
            "repost" -> "إعادة النشر"
            "story_meta" -> "بيانات القصص"
            "media_other" -> "محتوى وسائط آخر"
            "media_deleted" -> "محذوفة مؤخراً"
            "ad_clicked" -> "إعلانات منقورة"
            "ad_viewed" -> "إعلانات مشاهدة"
            "post_viewed" -> "منشورات مشاهدة"
            "video_watched" -> "فيديوهات مشاهدة"
            "advertiser" -> "المعلنون"
            "ad_preference" -> "تفضيلات الإعلانات"
            "insight" -> "إحصائيات الحساب"
            "preference" -> "تفضيلات التطبيق"
            "off_meta" -> "تطبيقات خارج إنستغرام"
            "ai_chat" -> "محادثات AI"
            "chat_index" -> "فهرس المحادثات"
            "avatar_item" -> "متجر الأفاتار"
            "gift" -> "الهدايا"
            "instant" -> "اللحظات"
            "monetization" -> "تحقيق الدخل"
            "report" -> "البلاغات"
            "shopping" -> "التسوق"
            "edit" -> "التعديلات"
            else -> "أخرى"
        }
    } else {
        when (category) {
            "all" -> "All"
            "saved_post" -> "Saved posts"
            "saved_music" -> "Saved music"
            "like" -> "Post likes"
            "like_comment" -> "Comment likes"
            "comment" -> "Comments"
            "story_view" -> "Story views"
            "story_like" -> "Story likes"
            "story_poll" -> "Story polls"
            "story_question" -> "Story questions"
            "story_quiz" -> "Story quizzes"
            "story_emoji" -> "Emoji reactions"
            "story_slider" -> "Emoji sliders"
            "story_sticker" -> "Sticker reactions"
            "story_other" -> "Other story activity"
            "search_profile" -> "Profile searches"
            "search_word" -> "Word searches"
            "search_recent" -> "Recent searches"
            "link_history" -> "Link history"
            "login" -> "Logins"
            "logout" -> "Logouts"
            "profile_activity" -> "Profile activity"
            "profile_change" -> "Profile changes"
            "privacy_change" -> "Privacy changes"
            "status_change" -> "Status changes"
            "location" -> "Last location"
            "signup" -> "Signup details"
            "security" -> "Security"
            "note" -> "Notes"
            "note_interaction" -> "Note interactions"
            "friend_map" -> "Friend map"
            "personal_info" -> "Personal info"
            "repost" -> "Reposts"
            "story_meta" -> "Story metadata"
            "media_other" -> "Other media"
            "media_deleted" -> "Recently deleted"
            "ad_clicked" -> "Ads clicked"
            "ad_viewed" -> "Ads viewed"
            "post_viewed" -> "Posts viewed"
            "video_watched" -> "Videos watched"
            "advertiser" -> "Advertisers"
            "ad_preference" -> "Ad preferences"
            "insight" -> "Insights"
            "preference" -> "Preferences"
            "off_meta" -> "Off-Meta apps"
            "ai_chat" -> "AI chats"
            "chat_index" -> "Chat index"
            "avatar_item" -> "Avatar store"
            "gift" -> "Gifts"
            "instant" -> "Instants"
            "monetization" -> "Monetization"
            "report" -> "Reports"
            "shopping" -> "Shopping"
            "edit" -> "Edits"
            else -> "Other"
        }
    }
}

val ArabicStrings = VaultStrings(
    isArabic = true,
    appName = "InstInfo",
    offlineBadge = "محلي ١٠٠٪ • بلا إنترنت",
    welcomeTitle = "أرشيف إنستغرام الخاص بك",
    welcomeSubtitle = "اقرأ ورتّب وتصفّح ملف تصدير إنستغرام (HTML + الصور والفيديو والصوت) محلياً بالكامل على هاتفك.",
    welcomePrivacyNote = "لا إنترنت، لا حساب، لا إعلانات، ولا يتم تعديل ملفات التصدير أبداً (للقراءة فقط).",
    pickExportFolder = "اختر مجلد التصدير",
    pickZipFile = "افتح ملف ZIP مباشرة",
    zipSupportHint = "يدعم ملف ZIP واحد أو عدة ملفات مقسمة — بدون فك ضغط يدوي",
    continueToHome = "فتح الرئيسية",
    reindexButton = "إعادة الفهرسة",
    resumeIndexButton = "استكمال الفهرسة",
    cancelButton = "إيقاف",
    indexingInProgress = "جارٍ فهرسة التصدير…",
    phaseScanning = "اكتشاف الملفات والمجلدات",
    phaseZipReading = "قراءة وتصنيف أرشيف ZIP",
    phaseMedia = "فهرسة الوسائط والصوتيات والملصقات",
    phaseHtml = "تحليل صفحات HTML",
    phaseMessages = "ترتيب المحادثات والرسائل",
    phaseDone = "اكتملت الفهرسة بنجاح",
    phaseCancelled = "تم إيقاف الفهرسة",
    phaseError = "تعذّرت الفهرسة",
    lowStorageError = "المساحة التخزينية غير كافية لفك ضغط ملف ZIP.",
    indexingFailedBanner = "توقفت الفهرسة بسبب خطأ. اضغط لإعادة المحاولة أو فتح التشخيص.",
    indexingFinishedBanner = "تمت فهرسة جميع الملفات وتصنيفها بنجاح.",
    indexedFilesLabel = "الملفات المفهرسة",
    lastIndexedLabel = "آخر فهرسة",
    neverIndexed = "لم تتم الفهرسة بعد",
    navHome = "الرئيسية",
    navMessages = "الرسائل",
    navGallery = "المكتبة",
    navActivity = "النشاط",
    navSettings = "الإعدادات",
    sectionProfile = "ملفي",
    sectionProfileDesc = "البيانات الشخصية والحساب",
    sectionFollowers = "المتابعون",
    sectionFollowersDesc = "المتابعون وأتابع والطلبات",
    sectionMessages = "الرسائل",
    sectionMessagesDesc = "المحادثات، البث، AI، والصوتيات",
    sectionGallery = "المكتبة",
    sectionGalleryDesc = "صور، فيديو، صوت، قصص، ملصقات",
    sectionActivity = "النشاط",
    sectionActivityDesc = "الإعجابات والتعليقات والدخول",
    sectionSaved = "المحفوظات",
    sectionSavedDesc = "المنشورات والموسيقى المحفوظة",
    sectionSearch = "البحث العام",
    sectionSearchDesc = "ابحث في كل الأرشيف",
    sectionDiagnostics = "التشخيص",
    sectionDiagnosticsDesc = "تغطية الملفات وتقرير JSON",
    sectionSettings = "الإعدادات",
    totalArchiveLabel = "ملف مسجّل",
    quickExploreTitle = "استكشف الأرشيف",
    profileUsername = "اسم المستخدم",
    profileDisplayName = "الاسم",
    profileBio = "البايو",
    profileEmail = "البريد الإلكتروني",
    profilePhone = "رقم الهاتف",
    profileCreated = "تاريخ الإنشاء",
    profileGender = "الجنس",
    profilePrivacy = "نوع الحساب",
    followersCount = "المتابعون",
    followingCount = "أتابع",
    openInInstagram = "فتح في إنستغرام",
    followBack = "إعادة المتابعة",
    noProfileFound = "لم يتم العثور على بيانات ملف شخصي بعد. تأكد من فهرسة ملف التصدير.",
    filterAll = "الكل",
    filterFollowers = "يتابعونك",
    filterFans = "لا تتابعهم",
    filterNotFollowingBack = "لا يتابعونك",
    filterFollowing = "أتابع",
    filterCloseFriends = "مقربون",
    filterPending = "طلبات معلقة",
    filterRecentRequests = "طلبات حديثة",
    filterUnfollowed = "ألغيت متابعتهم",
    filterRestricted = "مقيدون",
    filterBlocked = "محظورون",
    searchHint = "بحث…",
    noResults = "لا توجد نتائج مطابقة",
    messagesTabAll = "الكل",
    messagesTabInbox = "المحادثات",
    messagesTabRequests = "الطلبات",
    messagesTabBroadcast = "البث",
    messagesTabAi = "AI",
    mediaOnlyFilter = "الوسائط فقط",
    searchInChat = "بحث داخل المحادثة…",
    messageCountSuffix = "رسالة",
    sharedPostLabel = "مشاركة منشور",
    openPostLink = "فتح الرابط",
    audioAttachment = "مقطع صوتي",
    extensionlessAudioBadge = "صوت بلا امتداد",
    extensionlessPhotoBadge = "صورة بلا امتداد",
    stickerAttachment = "ملصق",
    videoAttachment = "فيديو",
    photoAttachment = "صورة",
    youLabel = "أنت",
    jumpToBottom = "النزول لآخر رسالة",
    tabAll = "الكل",
    tabPhotos = "صور",
    tabVideos = "فيديوهات",
    tabAudio = "صوتيات",
    tabStories = "قصص",
    tabPosts = "منشورات",
    tabStickers = "ملصقات",
    sourceAll = "كل المصادر",
    sourceMessages = "الرسائل",
    sourceMessageShared = "مشتركة",
    sourceStories = "القصص",
    sourcePosts = "المنشورات",
    sourceReposts = "إعادة نشر",
    sourceOther = "أخرى",
    sortNewest = "الأحدث",
    sortOldest = "الأقدم",
    sortLargest = "الأكبر حجماً",
    saveExportMedia = "حفظ / تصدير",
    mediaSavedSuccess = "تم حفظ النسخة بنجاح",
    mediaSaveFailed = "تعذّر حفظ الملف",
    loadMore = "عرض المزيد",
    showingOfFormat = "عرض %1\$d من %2\$d",
    actAll = "الكل",
    actSavedPosts = "منشورات محفوظة",
    actSavedMusic = "موسيقى محفوظة",
    actLikes = "الإعجابات",
    actComments = "التعليقات",
    actStoryViews = "قصص مشاهدة",
    actStoryLikes = "إعجابات القصص",
    actStoryPolls = "التصويتات",
    actStoryQuestions = "الأسئلة",
    actStoryQuizzes = "الاختبارات",
    actStoryReactions = "تفاعلات القصص",
    actSearches = "سجل البحث",
    actLinks = "سجل الروابط",
    actProfileChanges = "تغييرات الملف",
    actLogins = "جلسات الدخول",
    actAds = "الإعلانات",
    actAdvertisers = "المعلنون",
    actNotes = "الملاحظات",
    actReposts = "إعادة النشر",
    actInsights = "الإحصائيات",
    actOther = "أخرى (عام)",
    globalSearchTitle = "البحث العام",
    globalSearchHint = "ابحث في الأسماء، الرسائل، المحفوظات، الوسائط…",
    groupFollowers = "المتابعون والأشخاص",
    groupThreads = "المحادثات",
    groupMessages = "الرسائل",
    groupActivities = "النشاط والمحفوظات",
    groupMedia = "الوسائط",
    diagnosticsTitle = "التشخيص وتغطية الملفات",
    htmlCoverageTitle = "تغطية صفحات HTML",
    htmlFoundLabel = "HTML المكتشفة",
    htmlProcessedLabel = "HTML المعالجة",
    totalDiscoveredLabel = "إجمالي الملفات",
    totalLoggedLabel = "المسجّلة في التقرير",
    coverageMatched = "تغطية كاملة ١٠٠٪",
    coverageGapPrefix = "ملفات متبقية:",
    exportDiagnosticsJson = "تصدير التقرير (diagnostics.json)",
    statusOk = "تم",
    statusEmpty = "فارغ",
    statusError = "خطأ",
    statusOther = "ملف آخر",
    diagnosticsExported = "تم تصدير تقرير التشخيص بنجاح",
    extensionlessAudioLabel = "صوتيات بلا امتداد",
    extensionlessPhotoLabel = "صور بلا امتداد",
    stickersCountLabel = "الملصقات المصنّفة",
    mediaCountLabel = "الوسائط",
    errorsCountLabel = "الأخطاء",
    itemsLabel = "عنصر",
    settingsTitle = "الإعدادات",
    languageLabel = "اللغة / Language",
    arabicLabel = "العربية (RTL)",
    englishLabel = "English (LTR)",
    themeLabel = "المظهر",
    themeSystem = "النظام",
    themeLight = "فاتح",
    themeDark = "داكن",
    myNamesTitle = "أسمائي في الرسائل",
    myNamesDesc = "اكتب الأسماء أو الرموز التي يظهر بها حسابك في h2 (مثل ✖️ أو اسمك) لضبط تمييز رسائلك بدقة.",
    addNameHint = "أضف اسماً أو رمزاً…",
    addButton = "إضافة",
    reapplyNames = "تطبيق على الرسائل الحالية",
    namesAppliedToast = "تم تحديث تمييز المرسل في الرسائل",
    exportFolderTitle = "مصدر التصدير",
    changeFolder = "تغيير المجلد",
    sourceTypeZip = "ملف ZIP",
    sourceTypeFolder = "مجلد",
    dataActionsTitle = "إدارة الفهرسة المحلية",
    deleteIndexTitle = "حذف الفهرسة المحلية",
    deleteIndexDesc = "يمسح قاعدة البيانات المحلية فقط دون لمس ملفات التصدير الأصلية أبداً.",
    deleteIndexConfirmTitle = "تأكيد حذف الفهرسة",
    deleteIndexConfirmBody = "هل تريد مسح الفهرسة المحلية من التطبيق؟ لن يتم حذف أو تعديل أي ملف داخل مجلد التصدير على الهاتف.",
    deleteConfirmBtn = "حذف الفهرسة",
    exportIndexJson = "تصدير الفهرسة كـ JSON",
    indexExported = "تم تصدير الفهرسة بنجاح",
    exportFailed = "تعذّر التصدير",
    backLabel = "رجوع",
    closeLabel = "إغلاق",
    activeIndexingShortcut = "الفهرسة قيد التشغيل — اضغط لمتابعة التقدّم"
)

val EnglishStrings = VaultStrings(
    isArabic = false,
    appName = "InstInfo",
    offlineBadge = "100% Local • Offline",
    welcomeTitle = "Your Private Instagram Archive",
    welcomeSubtitle = "Parse, organize, and browse your Instagram HTML data export and media completely offline on your phone.",
    welcomePrivacyNote = "No internet, no account, no ads. Your original export files are never modified (read-only).",
    pickExportFolder = "Choose Export Folder",
    pickZipFile = "Open ZIP File Directly",
    zipSupportHint = "Supports single or multi-part ZIP exports — no manual unzipping",
    continueToHome = "Open Home",
    reindexButton = "Re-index",
    resumeIndexButton = "Resume Index",
    cancelButton = "Cancel",
    indexingInProgress = "Indexing export…",
    phaseScanning = "Discovering files & folders",
    phaseZipReading = "Reading & classifying ZIP archive",
    phaseMedia = "Indexing media, audio & stickers",
    phaseHtml = "Parsing HTML pages",
    phaseMessages = "Ordering chats & messages",
    phaseDone = "Indexing complete",
    phaseCancelled = "Indexing paused",
    phaseError = "Indexing failed",
    lowStorageError = "Not enough free storage to extract the ZIP archive.",
    indexingFailedBanner = "Indexing stopped due to an error. Tap to retry or inspect Diagnostics.",
    indexingFinishedBanner = "All files were indexed and classified successfully.",
    indexedFilesLabel = "Indexed files",
    lastIndexedLabel = "Last indexed",
    neverIndexed = "Not indexed yet",
    navHome = "Home",
    navMessages = "Messages",
    navGallery = "Gallery",
    navActivity = "Activity",
    navSettings = "Settings",
    sectionProfile = "Profile",
    sectionProfileDesc = "Account details & bio",
    sectionFollowers = "Followers",
    sectionFollowersDesc = "Followers, following & requests",
    sectionMessages = "Messages",
    sectionMessagesDesc = "Chats, broadcast, AI & voice notes",
    sectionGallery = "Gallery",
    sectionGalleryDesc = "Photos, videos, audio, stories, stickers",
    sectionActivity = "Activity",
    sectionActivityDesc = "Likes, comments & logins",
    sectionSaved = "Saved",
    sectionSavedDesc = "Saved posts & music",
    sectionSearch = "Search",
    sectionSearchDesc = "Search across everything",
    sectionDiagnostics = "Diagnostics",
    sectionDiagnosticsDesc = "File coverage & JSON report",
    sectionSettings = "Settings",
    totalArchiveLabel = "files logged",
    quickExploreTitle = "Explore Archive",
    profileUsername = "Username",
    profileDisplayName = "Name",
    profileBio = "Bio",
    profileEmail = "Email",
    profilePhone = "Phone",
    profileCreated = "Created",
    profileGender = "Gender",
    profilePrivacy = "Account Privacy",
    followersCount = "Followers",
    followingCount = "Following",
    openInInstagram = "Open in Instagram",
    followBack = "Follow Back",
    noProfileFound = "No profile data indexed yet. Choose your export file to start.",
    filterAll = "All",
    filterFollowers = "Followers",
    filterFans = "Fans",
    filterNotFollowingBack = "Not Following Back",
    filterFollowing = "Following",
    filterCloseFriends = "Close Friends",
    filterPending = "Pending",
    filterRecentRequests = "Recent Requests",
    filterUnfollowed = "Unfollowed",
    filterRestricted = "Restricted",
    filterBlocked = "Blocked",
    searchHint = "Search…",
    noResults = "No matching results",
    messagesTabAll = "All",
    messagesTabInbox = "Inbox",
    messagesTabRequests = "Requests",
    messagesTabBroadcast = "Broadcast",
    messagesTabAi = "AI",
    mediaOnlyFilter = "Media only",
    searchInChat = "Search in chat…",
    messageCountSuffix = "msgs",
    sharedPostLabel = "Shared post",
    openPostLink = "Open link",
    audioAttachment = "Voice note",
    extensionlessAudioBadge = "No extension",
    extensionlessPhotoBadge = "No extension",
    stickerAttachment = "Sticker",
    videoAttachment = "Video",
    photoAttachment = "Photo",
    youLabel = "You",
    jumpToBottom = "Jump to latest",
    tabAll = "All",
    tabPhotos = "Photos",
    tabVideos = "Videos",
    tabAudio = "Audio",
    tabStories = "Stories",
    tabPosts = "Posts",
    tabStickers = "Stickers",
    sourceAll = "All sources",
    sourceMessages = "Messages",
    sourceMessageShared = "Shared",
    sourceStories = "Stories",
    sourcePosts = "Posts",
    sourceReposts = "Reposts",
    sourceOther = "Other",
    sortNewest = "Newest",
    sortOldest = "Oldest",
    sortLargest = "Largest",
    saveExportMedia = "Save / Export",
    mediaSavedSuccess = "Media saved successfully",
    mediaSaveFailed = "Failed to save file",
    loadMore = "Load more",
    showingOfFormat = "Showing %1\$d of %2\$d",
    actAll = "All",
    actSavedPosts = "Saved posts",
    actSavedMusic = "Saved music",
    actLikes = "Likes",
    actComments = "Comments",
    actStoryViews = "Story views",
    actStoryLikes = "Story likes",
    actStoryPolls = "Polls",
    actStoryQuestions = "Questions",
    actStoryQuizzes = "Quizzes",
    actStoryReactions = "Story reactions",
    actSearches = "Searches",
    actLinks = "Link history",
    actProfileChanges = "Profile changes",
    actLogins = "Login activity",
    actAds = "Ads",
    actAdvertisers = "Advertisers",
    actNotes = "Notes",
    actReposts = "Reposts",
    actInsights = "Insights",
    actOther = "Other (generic)",
    globalSearchTitle = "Global Search",
    globalSearchHint = "Search names, messages, saved, media…",
    groupFollowers = "People & Followers",
    groupThreads = "Threads",
    groupMessages = "Messages",
    groupActivities = "Activity & Saved",
    groupMedia = "Media",
    diagnosticsTitle = "Diagnostics & Coverage",
    htmlCoverageTitle = "HTML Coverage",
    htmlFoundLabel = "HTML Found",
    htmlProcessedLabel = "HTML Processed",
    totalDiscoveredLabel = "Total Files",
    totalLoggedLabel = "Logged Files",
    coverageMatched = "100% Complete Coverage",
    coverageGapPrefix = "Remaining:",
    exportDiagnosticsJson = "Export Report (diagnostics.json)",
    statusOk = "OK",
    statusEmpty = "Empty",
    statusError = "Error",
    statusOther = "Asset",
    diagnosticsExported = "Diagnostics report exported",
    extensionlessAudioLabel = "Extensionless audio",
    extensionlessPhotoLabel = "Extensionless photos",
    stickersCountLabel = "Classified stickers",
    mediaCountLabel = "Media",
    errorsCountLabel = "Errors",
    itemsLabel = "items",
    settingsTitle = "Settings",
    languageLabel = "Language / اللغة",
    arabicLabel = "العربية (RTL)",
    englishLabel = "English (LTR)",
    themeLabel = "Appearance",
    themeSystem = "System",
    themeLight = "Light",
    themeDark = "Dark",
    myNamesTitle = "My Sender Names",
    myNamesDesc = "Add names or symbols that represent your account in message h2 tags (e.g. ✖️) to accurately identify your messages.",
    addNameHint = "Add a name or symbol…",
    addButton = "Add",
    reapplyNames = "Apply to existing messages",
    namesAppliedToast = "Sender ownership updated",
    exportFolderTitle = "Export Source",
    changeFolder = "Change Folder",
    sourceTypeZip = "ZIP Archive",
    sourceTypeFolder = "Folder",
    dataActionsTitle = "Local Index Storage",
    deleteIndexTitle = "Delete Local Index",
    deleteIndexDesc = "Clears only the local SQLite database. Your original export files are never touched.",
    deleteIndexConfirmTitle = "Confirm Index Deletion",
    deleteIndexConfirmBody = "Clear the local database? No files in your Instagram export folder will be modified or deleted.",
    deleteConfirmBtn = "Delete Index",
    exportIndexJson = "Export Index as JSON",
    indexExported = "Index JSON exported",
    exportFailed = "Export failed",
    backLabel = "Back",
    closeLabel = "Close",
    activeIndexingShortcut = "Indexing in progress — tap to view progress"
)

fun stringsFor(language: String): VaultStrings =
    if (language == "en") EnglishStrings else ArabicStrings

val LocalVaultStrings = staticCompositionLocalOf { ArabicStrings }
