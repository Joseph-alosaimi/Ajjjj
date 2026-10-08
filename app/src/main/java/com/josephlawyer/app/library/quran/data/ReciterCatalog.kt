package com.josephlawyer.app.library.quran.data

/**
 * فهرس قرّاء القرآن الكريم من خوادم MP3Quran (روابط مُتحقَّق منها).
 * تم تصحيح مسارات القراء بما فيها عبدالله خياط (kyat) وسيد رمضان (sayed).
 */
object ReciterCatalog {

    val allReciters: List<Reciter> by lazy {
        listOf(
            Reciter(1, "فارس عباد", "Fares Abbad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/frs_a"),
            Reciter(2, "ياسر الدوسري", "Yasser Al-Dosari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/yasser"),
            Reciter(3, "أحمد السويلم", "Ahmed Al-Swailem", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/swlim/Rewayat-Hafs-A-n-Assem"),
            Reciter(4, "أحمد النفيس", "Ahmad Al Nufais", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/nufais/Rewayat-Hafs-A-n-Assem"),
            Reciter(5, "أحمد خليل شاهين", "Ahmad Shaheen", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/shaheen/Rewayat-Hafs-A-n-Assem"),
            Reciter(6, "أحمد ديبان", "Ahmad Deban", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Hafs-A-n-Assem"),
            Reciter(7, "أحمد طالب بن حميد", "Ahmad Talib bin Humaid", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_binhameed/Rewayat-Hafs-A-n-Assem"),
            Reciter(8, "أحمد عيسى المعصراوي", "Ahmad Issa Al Maasaraawi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_maasaraawi/Rewayat-Hafs-A-n-Assem"),
            Reciter(9, "أنس العمادي", "Anas Alemadi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_alemadi/Rewayat-Hafs-A-n-Assem"),
            Reciter(10, "إبراهيم الدوسري", "Ibrahim Aldosari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/ibrahim_dosri/Rewayat-Hafs-A-n-Assem"),
            Reciter(11, "إبراهيم الشهري", "Ibrahim Al-Shahri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/Ibrahim-Al-Shahri/Rewayat-Hafs-A-n-Assem"),
            Reciter(12, "إسلام صبحي", "Islam Sobhi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem"),
            Reciter(13, "الوليد الشمسان", "Alwaleed Alshamsan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/shamsan/Rewayat-Hafs-A-n-Assem"),
            Reciter(14, "بدر التركي", "Bader Alturki", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/bader/Rewayat-Hafs-A-n-Assem"),
            Reciter(15, "بيشه وا قادر الكردي", "Peshawa Qadr Al-Kurdi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/peshawa/Rewayat-Hafs-A-n-Assem"),
            Reciter(16, "جنيد آدم عبدالله", "Junaid Adam Abdullah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/J-Abdullah/Rewayat-Hafs-A-n-Assem"),
            Reciter(17, "حسن الدغريري", "Hassan Aldaghriri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/H-Aldaghriri/Rewayat-Hafs-A-n-Assem"),
            Reciter(18, "حسن صالح", "Hasan Saleh", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/h_saleh/Rewayat-Hafs-A-n-Assem"),
            Reciter(19, "خالد الزيادي", "Khalid Alziyadi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/K-Alzadi/Rewayat-Hafs-A-n-Assem"),
            Reciter(20, "خالد كريم محمدي", "Khalid Mohammadi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/kh_mohammadi/Rewayat-Hafs-A-n-Assem"),
            Reciter(21, "سعد المقرن", "Saad Almqren", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/saad/Rewayat-Hafs-A-n-Assem"),
            Reciter(22, "سلمان الصديق", "Salman Alsadeiq", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/s_sadeiq/Rewayat-Hafs-A-n-Assem"),
            Reciter(23, "سيد أحمد هاشمي", "Sayed Ahmad Hashemi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/s_hashemi/Rewayat-Hafs-A-n-Assem"),
            Reciter(24, "صالح الشمراني", "Saleh Alshamrani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/shamrani/Rewayat-Hafs-A-n-Assem"),
            Reciter(25, "صالح القريشي", "Saleh Alquraishi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/s_alquraishi/Rewayat-Hafs-A-n-Assem"),
            Reciter(26, "عاصم اللحیدان", "Asim Al-Luhaidan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/asim/Rewayat-Hafs-A-n-Assem"),
            Reciter(27, "عبدالإله بن عون", "Abdulelah bin Aoun", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_binaoun/Rewayat-Hafs-A-n-Assem"),
            Reciter(28, "عبدالبديع غيلان", "Abdulbadi Ghailan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/A-Ghailan/Rewayat-Hafs-A-n-Assem"),
            Reciter(29, "عبدالرحمن السويّد", "Abdulrahman Alsuwayid", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_swaiyd/Rewayat-Hafs-A-n-Assem"),
            Reciter(30, "عبدالرحمن الشحات", "Abdulrahman Alshahhat", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_alshahhat/Rewayat-Hafs-A-n-Assem"),
            Reciter(31, "عبدالرحمن بن عبدالرزاق البدر", "Abdul Rahman bin Abdul Razzaq Al Badr", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/A-AlBadr/Rewayat-Hafs-A-n-Assem"),
            Reciter(32, "عبدالرشيد صوفي", "Abdulrasheed Soufi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/soufi/Rewayat-Hafs-A-n-Assem"),
            Reciter(33, "عبدالعزيز التركي", "Abdulaziz Alturki", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_turki/Rewayat-Hafs-A-n-Assem"),
            Reciter(34, "عبدالعزيز العسيري", "Abdulaziz Alasiri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/abdulazizasiri/Rewayat-Hafs-A-n-Assem"),
            Reciter(35, "عبدالكريم الحازمي", "Abdulkareem Alhazmi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_alhazmi/Rewayat-Hafs-A-n-Assem"),
            Reciter(36, "عبدالله القرافي", "Abdullah Alqarafi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_alqrafi/Rewayat-Hafs-A-n-Assem"),
            Reciter(37, "عبدالله الموسى", "Abdullah Al-Mousa", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/mousa/Rewayat-Hafs-A-n-Assem"),
            Reciter(38, "عبدالله بخاري", "Abdullah Bukhari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_bukhari/Rewayat-Hafs-A-n-Assem"),
            Reciter(39, "عبدالله عبدل", "Abdullah Abdal", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/a_abdl/Rewayat-Hafs-A-n-Assem"),
            Reciter(40, "عبدالله كامل", "Abdullah Kamel", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/kamel/Rewayat-Hafs-A-n-Assem"),
            Reciter(41, "عليجان قوري حمدان", "Alijon Qori", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/Alijon/Rewayat-Hafs-A-n-Assem"),
            Reciter(42, "عمر الدريويز", "Omar Al Darweez", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/darweez/Rewayat-Hafs-A-n-Assem"),
            Reciter(43, "عيسى عمر سناكو", "Issa Omar Sanankoua", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/i_sanankoua/Rewayat-Hafs-A-n-Assem"),
            Reciter(44, "فؤاد الخامري", "Fouad Alkhamery", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/f_khamery/Rewayat-Hafs-A-n-Assem"),
            Reciter(45, "فيصل الهاجري", "Faisal Al-Hajry", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/f_hajry/Rewayat-Hafs-A-n-Assem"),
            Reciter(46, "مال الله عبدالرحمن الجابر", "Mal-Allah Abdulrhman Aljaber", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/mal-allah_jaber/Rewayat-Hafs-A-n-Assem"),
            Reciter(47, "محمد أيوب", "Mohammed Ayyub", "حفص عن عاصم - تلاوة مميزة", "Rewayat Hafs A'n Assem - Featured Recitation", "https://server16.mp3quran.net/ayyoub2/Rewayat-Hafs-A-n-Assem"),
            Reciter(48, "محمد الزبيدي", "Mohammed Al-Zubaidi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/M-AlZubaidi/Rewayat-Hafs-A-n-Assem"),
            Reciter(49, "محمد الفقيه", "Muhammad Al Faqih", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/M_Alfaqih/Rewayat-Hafs-A-n-Assem"),
            Reciter(50, "محمد برهجي", "Muhammad Burhaji", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/M_Burhaji/Rewayat-Hafs-A-n-Assem"),
            Reciter(51, "محمود حرفوش", "Mahmoud Harfoush", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/M-Harfoush/Rewayat-Hafs-A-n-Assem"),
            Reciter(52, "محمود عبدالحكم", "Mahmoud Abdul Hakam", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/m_abdelhakam/Rewayat-Hafs-A-n-Assem"),
            Reciter(53, "مختار الحاج", "Mukhtar Al-Haj", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/mukhtar_haj/Rewayat-Hafs-A-n-Assem"),
            Reciter(54, "مشاري العفاسي", "Mishary Alafasi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/afs"),
            Reciter(55, "مفتاح السلطني", "Muftah Alsaltany", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/muftah_sultany/Rewayat-Hafs-A-n-Assem"),
            Reciter(56, "نذير المالكي", "Nathier Almalki", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/nathier/Rewayat-Hafs-A-n-Assem"),
            Reciter(57, "هارون بقائي", "Haroon Baqai", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/h_baqai/Rewayat-Hafs-A-n-Assem"),
            Reciter(58, "هاشم أبو دلال", "Hashim Abu Dalal", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/h_abudalal/Rewayat-Hafs-A-n-Assem"),
            Reciter(59, "هيثم الجدعاني", "Hitham Aljadani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server16.mp3quran.net/hitham/Rewayat-Hafs-A-n-Assem"),
            Reciter(60, "هيثم الدخين", "Haitham Aldukhain", "حفص عن عاصم - تلاوة مميزة", "Rewayat Hafs A'n Assem - Featured Recitation", "https://server16.mp3quran.net/h_dukhain/Rewayat-Hafs-A-n-Assem"),
            Reciter(61, "ياسر سلامة", "Yasser Salamah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/salamah/Rewayat-Hafs-A-n-Assem"),
            Reciter(62, "يوسف العيدروس", "Yusuf ALaidroos", "حفص عن عاصم - تلاوة مميزة", "Rewayat Hafs A'n Assem - Featured Recitation", "https://server16.mp3quran.net/Y_ALaidroos/Rewayat-Hafs-A-n-Assem"),
            Reciter(63, "عبدالباسط عبدالصمد", "Abdulbasit Abdulsamad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/basit"),
            Reciter(64, "محمود خليل الحصري", "Mahmoud Khalil Al-Hussary", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server13.mp3quran.net/husr"),
            Reciter(65, "ماهر المعيقلي", "Maher Al Meaqli", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/maher"),
            Reciter(66, "سعد الغامدي", "Saad Al-Ghamdi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/s_gmd"),
            Reciter(67, "أحمد بن علي العجمي", "Ahmad Al-Ajmy", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/ajm"),
            Reciter(68, "شيخ أبو بكر الشاطري", "Shaik Abu Bakr Al Shatri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/shatri"),
            Reciter(69, "سعود الشريم", "Saud Al-Shuraim", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/shur"),
            Reciter(70, "علي بن عبدالرحمن الحذيفي", "Ali Alhuthaifi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/hthfi"),
            Reciter(71, "محمد صديق المنشاوي", "Mohammed Siddiq Al-Minshawi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/minsh"),
            Reciter(72, "محمد أيوب", "Mohammed Ayyub", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/ayyub"),
            Reciter(73, "عبدالرحمن السديس", "Abdulrahman Alsudaes", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/sds"),
            Reciter(74, "ناصر القطامي", "Nasser Alqatami", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/qtm"),
            Reciter(75, "إدريس أبكر", "Idrees Abkr", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/abkr"),
            Reciter(76, "أحمد الحذيفي", "Ahmad Alhuthaifi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/ahmad_huth"),
            Reciter(77, "أحمد الحواشي", "Ahmad Al-Hawashi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/hawashi"),
            Reciter(78, "أحمد الطرابلسي", "Ahmed Al-trabulsi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/trabulsi"),
            Reciter(79, "أحمد صابر", "Ahmad Saber", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/saber"),
            Reciter(80, "أحمد عامر", "Ahmed Amer", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/Aamer"),
            Reciter(81, "أحمد نعينع", "Ahmad Nauina", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/ahmad_nu"),
            Reciter(82, "أكرم العلاقمي", "Akram Alalaqmi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/akrm"),
            Reciter(83, "إبراهيم الأخضر", "Ibrahim Al-Akdar", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/akdr"),
            Reciter(84, "إبراهيم الجبرين", "Ibrahim Al-Jebreen", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/jbreen"),
            Reciter(85, "إبراهيم الجرمي", "Ibrahim Aljormy", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/jormy"),
            Reciter(86, "إبراهيم السعدان", "Ibrahem Assadan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/IbrahemSadan"),
            Reciter(87, "إبراهيم العسيري", "Ibrahim Al-Asiri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/3siri"),
            Reciter(88, "الزين محمد أحمد", "Alzain Mohammad Ahmad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/alzain"),
            Reciter(89, "العشري عمران", "Alashri Omran", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/omran"),
            Reciter(90, "بندر بليله", "Bandar Balilah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/balilah"),
            Reciter(91, "توفيق الصايغ", "Tawfeeq As-Sayegh", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/twfeeq"),
            Reciter(92, "جمال الدين الزيلعي", "Jamal Addeen Alzailaie", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/zilaie"),
            Reciter(93, "جمال شاكر عبدالله", "Jamal Shaker Abdullah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/jamal"),
            Reciter(94, "جمعان العصيمي", "Jamaan Alosaimi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/jaman"),
            Reciter(95, "حاتم فريد الواعر", "Hatem Fareed Alwaer", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/hatem"),
            Reciter(96, "حمد الدغريري", "Hamad Al Daghriri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/hamad"),
            Reciter(97, "خالد الجليل", "Khalid Al-Jileel", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/jleel"),
            Reciter(98, "خالد الشريمي", "Khalid Al-Shoraimy", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/shoraimy"),
            Reciter(99, "خالد الغامدي", "Khalid Algamdi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/ghamdi"),
            Reciter(100, "خالد القحطاني", "Khaled Al-Qahtani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/qht"),
            Reciter(101, "خالد المهنا", "Khalid Almohana", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/mohna"),
            Reciter(102, "خالد الوهيبي", "Khalid Al-Wehabi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/whabi"),
            Reciter(103, "خالد عبدالكافي", "Khalid Abdulkafi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/kafi"),
            Reciter(104, "خليفة الطنيجي", "Khalifa Altunaiji", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/tnjy"),
            Reciter(105, "داود حمزة", "Dawood Hamza", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/hamza"),
            Reciter(106, "رامي الدعيس", "Rami Aldeais", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/rami"),
            Reciter(107, "رعد محمد الكردي", "Raad Al Kurdi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/kurdi"),
            Reciter(108, "رمضان شكور", "Ramadan Shakoor", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/shakoor"),
            Reciter(109, "زكي داغستاني", "Zaki Daghistani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/zaki"),
            Reciter(110, "سامي الحسن", "Sami Al-Hasn", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/sami_hsn"),
            Reciter(111, "سلمان العتيبي", "Salman Alotaibi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/salman"),
            Reciter(112, "سهل ياسين", "Sahl Yassin", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/shl"),
            Reciter(113, "سيد رمضان", "Sayeed Ramadan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/sayed"),
            Reciter(114, "شيرزاد عبدالرحمن طاهر", "Shirazad Taher", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/taher"),
            Reciter(115, "صابر عبدالحكم", "Saber Abdulhakm", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/hkm"),
            Reciter(116, "صالح آل طالب", "Saleh Al-Talib", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/tlb"),
            Reciter(117, "صالح الصاهود", "Saleh Alsahood", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/sahood"),
            Reciter(118, "صالح الهبدان", "Saleh Al-Habdan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/habdan"),
            Reciter(119, "صلاح البدير", "Salah Albudair", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/s_bud"),
            Reciter(120, "صلاح الهاشم", "Salah Alhashim", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/salah_hashim_m"),
            Reciter(121, "صلاح بو خاطر", "Slaah Bukhatir", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/bu_khtr"),
            Reciter(122, "عادل الكلباني", "Adel Al-Khalbany", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/a_klb"),
            Reciter(123, "عادل ريان", "Adel Ryyan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/ryan"),
            Reciter(124, "عبدالبارئ الثبيتي", "Abdelbari Al-Toubayti", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/thubti"),
            Reciter(125, "عبدالبارئ محمد", "Abdulbari Mohammad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/bari"),
            Reciter(126, "عبدالرحمن العوسي", "Abdulrahman Aloosi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/aloosi"),
            Reciter(127, "عبدالرحمن الماجد", "Abdulrahman Al-Majed", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/a_majed"),
            Reciter(128, "عبدالعزيز الأحمد", "Abdul Aziz Al-Ahmad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/a_ahmed"),
            Reciter(129, "عبدالعزيز الزهراني", "Abdulaziz Az-Zahrani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/zahrani"),
            Reciter(130, "عبدالغني عبدالله", "Abdulghani Abdullah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/malaysia/abdulgani"),
            Reciter(131, "عبدالله البريمي", "Abdullah Al-Burimi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/brmi"),
            Reciter(132, "عبدالله البعيجان", "Abdullah Albuajan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/buajan"),
            Reciter(133, "عبدالله الخلف", "Abdullah Al-Khalaf", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/khalf"),
            Reciter(134, "عبدالله الكندري", "Abdullah Al-Kandari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/Abdullahk"),
            Reciter(135, "عبدالله المطرود", "Abdullah Al-Mattrod", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/mtrod"),
            Reciter(136, "عبدالله بصفر", "Abdullah Basfer", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/bsfr"),
            Reciter(137, "عبدالله خياط", "Abdullah Khayyat", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/kyat"),
            Reciter(138, "عبدالله عواد الجهني", "Abdullah Al-Johany", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server13.mp3quran.net/jhn"),
            Reciter(139, "عبدالله غيلان", "Abdullah Qaulan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/gulan"),
            Reciter(140, "عبدالله فهمي", "Abdullah Fahmi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/malaysia/fhmi"),
            Reciter(141, "عبدالمجيد الأركاني", "Abdulmajeed Al-Arkani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/m_arkani"),
            Reciter(142, "عبدالمحسن الحارثي", "Abdulmohsin Al-Harthy", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/mohsin_harthi"),
            Reciter(143, "عبدالمحسن العبيكان", "Abdulmohsin Al-Obaikan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/obk"),
            Reciter(144, "عبدالمحسن العسكر", "Abdulmohsin Al-Askar", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/askr"),
            Reciter(145, "عبدالمحسن القاسم", "Abdulmohsen Al-Qasim", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/qasm"),
            Reciter(146, "عبدالهادي أحمد كناكري", "Abdulhadi Kanakeri", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/kanakeri"),
            Reciter(147, "عبدالودود حنيف", "Abdulwadood Haneef", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/wdod"),
            Reciter(148, "عبدالولي الأركاني", "Abdulwali Al-Arkani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/arkani"),
            Reciter(149, "عثمان الأنصاري", "Othman Al-Ansary", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/Othmn"),
            Reciter(150, "علي جابر", "Ali Jaber", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/a_jbr"),
            Reciter(151, "علي حجاج السويسي", "Ali Hajjaj Alsouasi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/hajjaj"),
            Reciter(152, "عماد زهير حافظ", "Emad Hafez", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/hafz"),
            Reciter(153, "فهد الكندري", "Fahad Al-Kandari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/kndri"),
            Reciter(154, "فواز الكعبي", "Fawaz Alkabi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/fawaz"),
            Reciter(155, "ماجد الزامل", "Majed Al-Zamil", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/zaml"),
            Reciter(156, "ماجد العنزي", "Majed Al-Enezi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/majd_onazi"),
            Reciter(157, "ماهر شخاشيرو", "Maher Shakhashero", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/shaksh"),
            Reciter(158, "محمد البخيت", "Mohammad Albukheet", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/bukheet"),
            Reciter(159, "محمد البراك", "Mohammed Al-Barrak", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server13.mp3quran.net/braak"),
            Reciter(160, "محمد الحافظ", "Muhammad Al-Hafiz", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/malaysia/hafz"),
            Reciter(161, "محمد الطبلاوي", "Mohammad Al-Tablaway", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/tblawi"),
            Reciter(162, "محمد اللحيدان", "Mohammed Al-Lohaidan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/lhdan"),
            Reciter(163, "محمد المحيسني", "Mohammed Al-Muhasny", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/mhsny"),
            Reciter(164, "محمد المنشد", "Mohammad AlMonshed", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/monshed"),
            Reciter(165, "محمد جبريل", "Mohammed Jibreel", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/jbrl"),
            Reciter(166, "محمد حفص علي", "Mohammed Hafas Ali", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/malaysia/hfs"),
            Reciter(167, "محمد خليل القارئ", "Mohammad Khalil Al-Qari", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/m_qari"),
            Reciter(168, "محمد خير النور", "Muhammed Khairul Anuar", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/malaysia/nor"),
            Reciter(169, "محمد رشاد الشريف", "Mohammad Rashad Alshareef", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server10.mp3quran.net/rashad"),
            Reciter(170, "محمد رفعت", "Mohammad Refat", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/refat"),
            Reciter(171, "محمد صالح عالم شاه", "Mohammad Saleh Alim Shah", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/shah"),
            Reciter(172, "محمد عبدالكريم", "Mohammad Abdullkarem", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/m_krm"),
            Reciter(173, "محمد عثمان خان", "Mohammed Osman Khan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/khan"),
            Reciter(174, "محمود الرفاعي", "Mahmood Al rifai", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/mrifai"),
            Reciter(175, "محمود علي البنا", "Mahmoud Ali  Albanna", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/bna"),
            Reciter(176, "مصطفى إسماعيل", "Mustafa Ismail", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/mustafa"),
            Reciter(177, "مصطفى اللاهوني", "Mustafa Al-Lahoni", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/lahoni"),
            Reciter(178, "مصطفى رعد العزاوي", "Mustafa raad Alazawy", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/ra3ad"),
            Reciter(179, "معيض الحارثي", "Moeedh Alharthi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/harthi"),
            Reciter(180, "منصور السالمي", "Mansour Al-Salemi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/mansor"),
            Reciter(181, "موسى بلال", "Mousa Bilal", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/bilal"),
            Reciter(182, "ناصر العصفور", "Nasser Alosfor", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/alosfor"),
            Reciter(183, "ناصر الماجد", "Nasser Almajed", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server14.mp3quran.net/nasser_almajed"),
            Reciter(184, "نبيل الرفاعي", "Nabil Al Rifay", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/nabil"),
            Reciter(185, "نعمة الحسان", "Neamah Al-Hassan", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/namh"),
            Reciter(186, "هاني الرفاعي", "Hani Arrifai", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/hani"),
            Reciter(187, "هزاع البلوشي", "Hazza Al-Balushi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server11.mp3quran.net/hazza"),
            Reciter(188, "وديع اليمني", "Wadeea Al-Yamani", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/wdee3"),
            Reciter(189, "وليد الدليمي", "Walid Al-Dulaimi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/dlami"),
            Reciter(190, "ياسر الفيلكاوي", "Yasser Al-Faylakawi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server6.mp3quran.net/fyl"),
            Reciter(191, "ياسر القرشي", "Yasser Al-Qurashi", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/qurashi"),
            Reciter(192, "يحيى حوا", "Yahya Hawwa", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server12.mp3quran.net/yahya"),
            Reciter(193, "يوسف الدغوش", "Youssef Edghouch", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server7.mp3quran.net/dgsh"),
            Reciter(194, "يوسف الشويعي", "Yousef Alshoaey", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server9.mp3quran.net/yousef"),
            Reciter(195, "يوسف بن نوح أحمد", "Yousef Bin Noah Ahmad", "حفص عن عاصم - مرتل", "Rewayat Hafs A'n Assem - Murattal", "https://server8.mp3quran.net/noah"),
            Reciter(196, "عبدالباسط عبدالصمد", "Abdulbasit Abdulsamad", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server7.mp3quran.net/basit/Almusshaf-Al-Mojawwad"),
            Reciter(197, "عبدالباسط عبدالصمد", "Abdulbasit Abdulsamad", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server7.mp3quran.net/basit/Rewayat-Warsh-A-n-Nafi"),
            Reciter(198, "محمود خليل الحصري", "Mahmoud Khalil Al-Hussary", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server13.mp3quran.net/husr/Rewayat-Qalon-A-n-Nafi"),
            Reciter(199, "محمود خليل الحصري", "Mahmoud Khalil Al-Hussary", "الدوري عن أبي عمرو - مرتل", "Rewayat Aldori A'n Abi Amr - Murattal", "https://server13.mp3quran.net/husr/Rewayat-Aldori-A-n-Abi-Amr"),
            Reciter(200, "محمود خليل الحصري", "Mahmoud Khalil Al-Hussary", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server13.mp3quran.net/husr/Rewayat-Warsh-A-n-Nafi"),
            Reciter(201, "محمود خليل الحصري", "Mahmoud Khalil Al-Hussary", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server13.mp3quran.net/husr/Almusshaf-Al-Mojawwad"),
            Reciter(202, "ماهر المعيقلي", "Maher Al Meaqli", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server12.mp3quran.net/maher/Almusshaf-Al-Mojawwad"),
            Reciter(203, "ماهر المعيقلي", "Maher Al Meaqli", "المصحف المعلم - المصحف المعلم", "Almusshaf Al Mo'lim - Almusshaf Al Mo'lim", "https://server12.mp3quran.net/maher/Almusshaf-Al-Mo-lim"),
            Reciter(204, "علي بن عبدالرحمن الحذيفي", "Ali Alhuthaifi", "شعبة  عن عاصم - مرتل", "Sho'bah A'n Asim - Murattal", "https://server9.mp3quran.net/hthfi/Rewayat-Sho-bah-A-n-Asim"),
            Reciter(205, "محمد صديق المنشاوي", "Mohammed Siddiq Al-Minshawi", "المصحف المعلم - المصحف المعلم", "Almusshaf Al Mo'lim - Almusshaf Al Mo'lim", "https://server10.mp3quran.net/minsh/Almusshaf-Al-Mo-lim"),
            Reciter(206, "محمد صديق المنشاوي", "Mohammed Siddiq Al-Minshawi", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server10.mp3quran.net/minsh/Almusshaf-Al-Mojawwad"),
            Reciter(207, "أحمد الطرابلسي", "Ahmed Al-trabulsi", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server10.mp3quran.net/trablsi"),
            Reciter(208, "أحمد ديبان", "Ahmad Deban", "ابن جماز عن أبي جعفر - مرتل", "Ibn Jammaz A'n Abi Ja'far - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Ibn-Jammaz-A-n-Abi-Ja-far"),
            Reciter(209, "أحمد ديبان", "Ahmad Deban", "هشام عن ابي عامر - مرتل", "Hesham A'n Abi A'mer - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Hesham-A-n-Abi-A-mer"),
            Reciter(210, "أحمد ديبان", "Ahmad Deban", "الدوري عن الكسائي - مرتل", "Rewayat AlDorai A'n Al-Kisa'ai - Murattal", "https://server16.mp3quran.net/deban/Rewayat-AlDorai-A-n-Al-Kisa-ai"),
            Reciter(211, "أحمد ديبان", "Ahmad Deban", "السوسي عن أبي عمرو - مرتل", "Rewayat Assosi A'n Abi Amr - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Assosi-A-n-Abi-Amr"),
            Reciter(212, "أحمد ديبان", "Ahmad Deban", "ابن ذكوان عن ابن عامر - مرتل", "Ibn Thakwan A'n Ibn Amer - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Ibn-Thakwan-A-n-Ibn-Amer"),
            Reciter(213, "أحمد ديبان", "Ahmad Deban", "ورش عن نافع من طريق الأزرق - مرتل", "Rewayat Warsh A'n Nafi' Men Tariq Alazraq - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Warsh-A-n-Nafi-Men-Tariq-Alazraq"),
            Reciter(214, "أحمد ديبان", "Ahmad Deban", "الدوري عن أبي عمرو - مرتل", "Rewayat Aldori A'n Abi Amr - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Aldori-A-n-Abi-Amr"),
            Reciter(215, "أحمد ديبان", "Ahmad Deban", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Qalon-A-n-Nafi"),
            Reciter(216, "أحمد ديبان", "Ahmad Deban", "البزي عن ابن كثير - مرتل", "Rewayat Albizi A'n Ibn Katheer - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Albizi-A-n-Ibn-Katheer"),
            Reciter(217, "أحمد ديبان", "Ahmad Deban", "قنبل عن ابن كثير - مرتل", "Rewayat Qunbol A'n Ibn Katheer - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Qunbol-A-n-Ibn-Katheer"),
            Reciter(218, "أحمد ديبان", "Ahmad Deban", "شعبة  عن عاصم - مرتل", "Sho'bah A'n Asim - Murattal", "https://server16.mp3quran.net/deban/Rewayat-Sho-bah-A-n-Asim"),
            Reciter(219, "إبراهيم الدوسري", "Ibrahim Aldosari", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server10.mp3quran.net/ibrahim_dosri/Rewayat-Warsh-A-n-Nafi"),
            Reciter(220, "إبراهيم كشيدان", "Ibrahim Kshidan", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server16.mp3quran.net/i_kshidan/Rewayat-Qalon-A-n-Nafi"),
            Reciter(221, "الدوكالي محمد العالم", "Addokali Mohammad Alalim", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server7.mp3quran.net/dokali"),
            Reciter(222, "العيون الكوشي", "Aloyoon Al-Koshi", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server11.mp3quran.net/koshi"),
            Reciter(223, "الفاتح محمد الزبير", "Alfateh Alzubair", "الدوري عن أبي عمرو - مرتل", "Rewayat Aldori A'n Abi Amr - Murattal", "https://server6.mp3quran.net/fateh"),
            Reciter(224, "القارئ ياسين", "Al-Qaria Yassen", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server11.mp3quran.net/qari"),
            Reciter(225, "رشيد إفراد", "Rasheed Ifrad", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server12.mp3quran.net/ifrad"),
            Reciter(226, "رشيد بلعالية", "Rachid Belalya", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server6.mp3quran.net/bl3/Rewayat-Warsh-A-n-Nafi"),
            Reciter(227, "صلاح الهاشم", "Salah Alhashim", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server12.mp3quran.net/salah_hashim_m/Rewayat-Qalon-A-n-Nafi"),
            Reciter(228, "طارق عبدالغني دعوب", "Tareq Abdulgani daawob", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server10.mp3quran.net/tareq"),
            Reciter(229, "عبد المجيب بنكيران", "Abdelmoujib Benkirane", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server16.mp3quran.net/A-Benkirane/Rewayat-Warsh-A-n-Nafi"),
            Reciter(230, "عبدالبارئ محمد", "Abdulbari Mohammad", "المصحف المعلم - المصحف المعلم", "Almusshaf Al Mo'lim - Almusshaf Al Mo'lim", "https://server12.mp3quran.net/bari/Almusshaf-Al-Mo-lim"),
            Reciter(231, "عبدالرشيد صوفي", "Abdulrasheed Soufi", "السوسي عن أبي عمرو - مرتل", "Rewayat Assosi A'n Abi Amr - Murattal", "https://server16.mp3quran.net/soufi/Rewayat-Assosi-A-n-Abi-Amr"),
            Reciter(232, "عبدالرشيد صوفي", "Abdulrasheed Soufi", "خلف عن حمزة - مرتل", "Rewayat Khalaf A'n Hamzah - Murattal", "https://server16.mp3quran.net/soufi/Rewayat-Khalaf-A-n-Hamzah"),
            Reciter(233, "عبدالعزيز سحيم", "Abdelaziz sheim", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server16.mp3quran.net/a_sheim/Rewayat-Warsh-A-n-Nafi"),
            Reciter(234, "عبدالله الموسى", "Abdullah Al-Mousa", "المصحف المعلم - المصحف المعلم", "Almusshaf Al Mo'lim - Almusshaf Al Mo'lim", "https://server14.mp3quran.net/mousa/Almusshaf-Al-Mo-lim"),
            Reciter(235, "عكاشة كميني", "Okasha Kameny", "البزي عن ابن كثير - مرتل", "Rewayat Albizi A'n Ibn Katheer - Murattal", "https://server16.mp3quran.net/okasha/Rewayat-Albizi-A-n-Ibn-Katheer"),
            Reciter(236, "علي بن عبدالرحمن الحذيفي", "Ali Alhuthaifi", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server9.mp3quran.net/huthifi_qalon"),
            Reciter(237, "عمر القزابري", "Omar Al-Qazabri", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server9.mp3quran.net/omar_warsh"),
            Reciter(238, "محمد أبو سنينة", "Muhammad Abu Sneina", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server16.mp3quran.net/sneineh/Rewayat-Qalon-A-n-Nafi"),
            Reciter(239, "محمد الأمين قنيوة", "Mohammed Al-Amin Qeniwa", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server16.mp3quran.net/qeniwa/Rewayat-Qalon-A-n-Nafi"),
            Reciter(240, "محمد الأيراوي", "Mohammad Al-Airawy", "ورش عن نافع من طريق الأزرق - مرتل", "Rewayat Warsh A'n Nafi' Men Tariq Alazraq - Murattal", "https://server6.mp3quran.net/earawi"),
            Reciter(241, "محمد الطبلاوي", "Mohammad Al-Tablaway", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server12.mp3quran.net/tblawi/Al-Mojawwad"),
            Reciter(242, "محمد سايد", "Mohammad Saayed", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server16.mp3quran.net/m_sayed/Rewayat-Warsh-A-n-Nafi"),
            Reciter(243, "محمد عبدالحكيم سعيد العبدالله", "Mohammad Al-Abdullah", "الدوري عن الكسائي - مرتل", "Rewayat AlDorai A'n Al-Kisa'ai - Murattal", "https://server9.mp3quran.net/abdullah/Rewayat-AlDorai-A-n-Al-Kisa-ai"),
            Reciter(244, "محمد عبدالحكيم سعيد العبدالله", "Mohammad Al-Abdullah", "البزي وقنبل عن ابن كثير - مرتل", "Rewayat Albizi and Qunbol A'n Ibn Katheer - Murattal", "https://server9.mp3quran.net/abdullah"),
            Reciter(245, "محمد عبدالكريم", "Mohammad Abdullkarem", "ورش عن نافع من طريق أبي بكر الأصبهاني - مرتل", "Rewayat Warsh A'n Nafi' Men  Tariq Abi Baker Alasbahani - Murattal", "https://server12.mp3quran.net/m_krm/Rewayat-Warsh-A-n-Nafi-Men-Tariq-Abi-Baker-Alasbahani"),
            Reciter(246, "محمود الشيمي", "Mahmood AlSheimy", "الدوري عن الكسائي - مرتل", "Rewayat AlDorai A'n Al-Kisa'ai - Murattal", "https://server10.mp3quran.net/sheimy"),
            Reciter(247, "محمود علي البنا", "Mahmoud Ali  Albanna", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server8.mp3quran.net/bna/Almusshaf-Al-Mojawwad"),
            Reciter(248, "مروان العكري", "Marwan Alakri", "قالون عن نافع - مرتل", "Rewayat Qalon A'n Nafi' - Murattal", "https://server16.mp3quran.net/m_akri/Rewayat-Qalon-A-n-Nafi"),
            Reciter(249, "مصطفى إسماعيل", "Mustafa Ismail", "المصحف المجود - المصحف المجود", "Almusshaf Al Mojawwad - Almusshaf Al Mojawwad", "https://server8.mp3quran.net/mustafa/Almusshaf-Al-Mojawwad"),
            Reciter(250, "مفتاح السلطني", "Muftah Alsaltany", "ابن ذكوان عن ابن عامر - مرتل", "Ibn Thakwan A'n Ibn Amer - Murattal", "https://server14.mp3quran.net/muftah_sultany/Rewayat_Ibn-Thakwan-A-n-Ibn-Amer"),
            Reciter(251, "مفتاح السلطني", "Muftah Alsaltany", "شعبة  عن عاصم - مرتل", "Sho'bah A'n Asim - Murattal", "https://server14.mp3quran.net/muftah_sultany/Rewayat_Sho-bah-A-n-Asim"),
            Reciter(252, "مفتاح السلطني", "Muftah Alsaltany", "الدوري عن الكسائي - مرتل", "Rewayat AlDorai A'n Al-Kisa'ai - Murattal", "https://server14.mp3quran.net/muftah_sultany/Rewayat-AlDorai-A-n-Al-Kisa-ai"),
            Reciter(253, "مفتاح السلطني", "Muftah Alsaltany", "الدوري عن أبي عمرو - مرتل", "Rewayat Aldori A'n Abi Amr - Murattal", "https://server14.mp3quran.net/muftah_sultany/Rewayat-Aldori-A-n-Abi-Amr"),
            Reciter(254, "نورين محمد صديق", "Noreen Mohammad Siddiq", "الدوري عن أبي عمرو - مرتل", "Rewayat Aldori A'n Abi Amr - Murattal", "https://server16.mp3quran.net/nourin_siddig/Rewayat-Aldori-A-n-Abi-Amr"),
            Reciter(255, "هشام الهراز", "Hicham Lharraz", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server16.mp3quran.net/H-Lharraz/Rewayat-Warsh-A-n-Nafi"),
            Reciter(256, "وليد النائحي", "Waleed Alnaehi", "قالون عن نافع من طريق أبي نشيط - مرتل", "Rewayat Qalon A'n Nafi' Men Tariq Abi Nasheet - Murattal", "https://server9.mp3quran.net/waleed"),
            Reciter(257, "ياسر المزروعي ", "Yasser Al-Mazroyee", "قراءة يعقوب الحضرمي بروايتي رويس وروح - مرتل", "Rewayat Rowis and Rawh A'n Yakoob Al Hadrami  - Murattal", "https://server9.mp3quran.net/mzroyee"),
            Reciter(258, "يونس اسويلص", "Younes Souilass", "ورش عن نافع - مرتل", "Rewayat Warsh A'n Nafi' - Murattal", "https://server16.mp3quran.net/souilass/Rewayat-Warsh-A-n-Nafi"),
        )
    }

    /** بحث فوري O(1) عن القارئ بالمعرّف بدلاً من المسح الخطي على 258 عنصراً. */
    val byId: Map<Int, Reciter> by lazy { allReciters.associateBy { it.id } }

    /** مصدر ملفات الآيات المفردة لقارئ: مجلد `verse.mp3quran.net/arabic/` ومعدّل البِت المتاح. */
    data class VerseSource(val folder: String, val bitrate: Int)

    /**
     * القرّاء الذين تتوفر لهم ملفات آيات مفردة على خادم `verse.mp3quran.net`
     * (مفهرسة بمعرّف القارئ في هذا الفهرس، وبنفس رواية التلاوة المطابقة).
     * روابط مُتحقَّق منها بطلبات HEAD (HTTP 200 / audio-mpeg).
     */
    private val verseSources: Map<Int, VerseSource> = mapOf(
        1 to VerseSource("fares_abbad", 64),                       // فارس عباد
        2 to VerseSource("yasser_aldossary", 128),                 // ياسر الدوسري
        54 to VerseSource("mishary_alafasy", 128),                 // مشاري العفاسي
        61 to VerseSource("yaser_salamah", 128),                   // ياسر سلامة
        63 to VerseSource("abdulbasit_abdulsamad", 128),           // عبدالباسط عبدالصمد - مرتل
        64 to VerseSource("mahmood_alhusary", 128),                // محمود خليل الحصري - مرتل
        65 to VerseSource("maher_almuaiqly", 128),                 // ماهر المعيقلي
        67 to VerseSource("ahmed_alajmy", 128),                    // أحمد بن علي العجمي
        68 to VerseSource("shaik_abu_baker_alshatri", 128),        // أبو بكر الشاطري
        69 to VerseSource("saud_alshuraim", 128),                  // سعود الشريم
        70 to VerseSource("ali_alhuthaify", 128),                  // علي الحذيفي
        71 to VerseSource("mohammad_alminshawi", 128),             // المنشاوي - مرتل
        72 to VerseSource("mohammad_ayyoub", 128),                 // محمد أيوب
        73 to VerseSource("abdurrahmaan_alsudais", 128),           // عبدالرحمن السديس
        74 to VerseSource("nasser_alqatami", 128),                 // ناصر القطامي
        81 to VerseSource("ahmed_neana", 128),                     // أحمد نعينع
        82 to VerseSource("akram_alalaqmy", 128),                  // أكرم العلاقمي
        83 to VerseSource("ibrahim_alakhdar", 32),                 // إبراهيم الأخضر
        100 to VerseSource("khalid_alqahtani", 128),               // خالد القحطاني
        104 to VerseSource("khalefa_altunaiji", 64),               // خليفة الطنيجي
        112 to VerseSource("sahl_yassin", 128),                    // سهل ياسين
        119 to VerseSource("salah_albudair", 128),                 // صلاح البدير
        121 to VerseSource("salaah_bukhatir", 128),                // صلاح بو خاطر
        135 to VerseSource("abdullah_almatroud", 128),             // عبدالله المطرود
        136 to VerseSource("abdullah_basfar", 128),                // عبدالله بصفر
        138 to VerseSource("abdullaah_aljohani", 128),             // عبدالله عواد الجهني
        145 to VerseSource("abdulmohsin_alqasim", 128),            // عبدالمحسن القاسم
        150 to VerseSource("ali_jaber", 64),                       // علي جابر
        151 to VerseSource("ali_hajjaj", 128),                     // علي حجاج السويسي
        161 to VerseSource("mohammad_altablaway", 128),            // محمد الطبلاوي
        165 to VerseSource("mohammad_jibreel", 128),               // محمد جبريل
        172 to VerseSource("mohammad_abdulkarim", 64),             // محمد عبدالكريم
        175 to VerseSource("mahmoud_ali_albanna", 32),             // محمود علي البنا
        186 to VerseSource("hani_alrifai", 128),                   // هاني الرفاعي
        196 to VerseSource("abdulbasit_abdulsamad_mujawwad", 128), // عبدالباسط - مجود
        201 to VerseSource("mahmood_alhusary_mujawwd", 128),       // الحصري - مجود
        206 to VerseSource("mohammad_alminshawi_mujawwd", 128),    // المنشاوي - مجود
    )

    /** مصدر ملفات الآيات للقارئ إن وُجد، وإلا `null` (فيُشغَّل ملف السورة كاملة). */
    fun verseSourceOf(reciterId: Int): VerseSource? = verseSources[reciterId]
}
