package chasm;

import java.util.Hashtable;

/** Runtime language selection. English is the fallback, including missing translations. */
public final class Localization {
    public static final int ENGLISH = 0, UKRAINIAN = 1;
    private static int language = ENGLISH;
    private static final Hashtable uk = new Hashtable();
    private static final String[] levels = {
        "ЕЛЕКТРОСТАНЦІЯ", "ВІЙСЬКОВА БАЗА", "ПІДЗЕМНА БАЗА", "ЯМА САРКОФАГА",
        "МЕРТВА РІЧКА", "ПІД ДЮНАМИ", "ГРОБНИЦЯ СМЕРТІ", "ПРОКЛЯТТЯ ФАРАОНІВ",
        "МІСТО ДАНДЕР", "ФОРТЕЦЯ СПУСТОШЕННЯ", "ПІДЗЕМНИЙ ЖАХ", "ФОРТЕЦЯ ПРИВИДА",
        "ДИВНИЙ ВИМІР", "ПОКИНУТІ В ЧАСІ", "ПЛІЧ-О-ПЛІЧ ІЗ ЖАХОМ", "ЗА МЕЖАМИ РЕАЛЬНОСТІ"
    };
    private static final String[][] briefs = {
        {"МІСІЯ 1: ЕЛЕКТРОСТАНЦІЯ", "Знайдіть картку в офісі.", "Увійдіть на станцію і", "перестрибніть службовий міст."},
        {"МІСІЯ 2: ВІЙСЬКОВА БАЗА", "Знайдіть картки на посту", "та складі. Перетніть зал,", "щоб дістатись холодильної."},
        {"МІСІЯ 3: ПІДЗЕМНА БАЗА", "Пройдіть службовими", "тунелями та залом турелі.", "Дістаньтесь пульта реактора."},
        {"МІСІЯ 4: САРКОФАГ", "Знайдіть зелену картку.", "Перестрибніть міст. Натисніть *", "і заманіть боса у вентилятор."},
        {"МІСІЯ 5: МЕРТВА РІЧКА", "Розлом веде до Єгипту.", "Стрибніть до ключа в руїнах.", "Відкрийте шлях до гробниці."},
        {"МІСІЯ 6: ПІД ДЮНАМИ", "Пройдіть тунелями до ключа.", "Перестрибніть виступ і", "відкрийте верхнє святилище."},
        {"МІСІЯ 7: ГРОБНИЦЯ СМЕРТІ", "Знайдіть золотий ключ.", "Стрибніть на міст через лаву", "та дістаньтесь гробниць."},
        {"МІСІЯ 8: СФІНКС", "Знайдіть ключ і перетніть", "виступ. Стріляйте у статую,", "знищте її або її охоронця."},
        {"МІСІЯ 9: МІСТО ДАНДЕР", "Стрибніть до ключа храму.", "Пройдіть критим проходом", "і відчиніть міську браму."},
        {"МІСІЯ 10: ФОРТЕЦЯ", "Дослідіть двір фортеці.", "Стрибніть до золотого ключа,", "відчиніть та зачистьте фортецю."},
        {"МІСІЯ 11: ПІДЗЕМЕЛЛЯ", "Дослідіть давні проходи.", "Стрибніть до ключа, потім", "відчиніть нижнє сховище."},
        {"МІСІЯ 12: ФОРТЕЦЯ ПРИВИДА", "Підніміться до архіву за", "ключем. Увімкніть перемикачі", "та заманіть привида у світло."},
        {"МІСІЯ 13: ДИВНИЙ ВИМІР", "Платформа везе через лаву", "до зеленої картки. Відчиніть", "та зачистьте двір розлому."},
        {"МІСІЯ 14: ПОКИНУТІ В ЧАСІ", "Пливіть через лаву по зелену", "картку. Потім знайдіть", "червону в наступному залі."},
        {"МІСІЯ 15: ПЛІЧ-О-ПЛІЧ", "Знайдіть зелену картку.", "Пливіть через лаву по червону", "та зачистьте верхній сектор."},
        {"МІСІЯ 16: ЗА МЕЖАМИ", "Пливіть через лаву по картку.", "Оглушіть Суддю часу, потім", "знищте його відкрите серце."}
    };
    static {
        add("ENABLE SOUND?","УВІМКНУТИ ЗВУК?"); add("YES","ТАК"); add("NO","НІ");
        add("4/6 SELECT   5 CONFIRM","4/6 ВИБІР   5 ГОТОВО");
        add("PLAY","ГРАТИ"); add("DEVELOPER OPTIONS","ПАРАМЕТРИ РОЗРОБНИКА"); add("ANGLE: ","КУТ: "); add("STATUS: ","СТАТУС: "); add("TIMINGS: ","ЧАС: "); add("GEOMETRY: ","ГЕОМЕТРІЯ: "); add("MODEL TIME: ","ЧАС МОДЕЛЕЙ: "); add("START MISSION","ПОЧАТИ МІСІЮ"); add("MAP: ","КАРТА: "); add("OPTIONS","НАЛАШТУВАННЯ");
        add("CONTROLS & HELP","КЕРУВАННЯ І ДОВІДКА"); add("EXIT GAME","ВИЙТИ З ГРИ");
        add("GAME PAUSED","ПАУЗА"); add("RESUME MISSION","ПРОДОВЖИТИ"); add("DEV MODE: ","РЕЖИМ РОЗРОБНИКА: ");
        add("SKIP TO NEXT LEVEL","ПРОПУСТИТИ РІВЕНЬ"); add("MAIN MENU","ГОЛОВНЕ МЕНЮ"); add("QUIT TO PHONE","ВИЙТИ З ГРИ");
        add("ON","УВІМК"); add("OFF","ВИМК"); add("EASY","ЛЕГКА"); add("CLASSIC","КЛАСИЧНА"); add("MEDIUM","СЕРЕДНЯ"); add("HARD","ВАЖКА");
        add("3D SHADING: ","ЗАТІНЕННЯ: "); add("MUSIC: ","МУЗИКА: "); add("SOUND FX: ","ЗВУКИ: ");
        add("DIFFICULTY: ","СКЛАДНІСТЬ: "); add("FAST PROFILE: ","ШВИДКИЙ РЕЖИМ: "); add("FLAT FLOORS: ","ПЛОСКА ПІДЛОГА: ");
        add("PERSPECTIVE: ","ПЕРСПЕКТИВА: "); add("LANGUAGE: ","МОВА: ");
        add("VERTEX COLOR","КОЛІР ВЕРШИН"); add("FLAT","ПЛОСКЕ"); add("FLAT+VERTEX","ПЛОСКЕ+ВЕРШИНИ"); add("TEXTURE","ТЕКСТУРИ");
        add("PRESS FIRE / 5 TO ENTER RIFT","НАТИСНІТЬ 5, ЩОБ ПОЧАТИ"); add("MISSIONS COMPLETE","МІСІЇ ВИКОНАНО");
        add("THE TIME JUDGE HAS FALLEN.","СУДДЮ ЧАСУ ПЕРЕМОЖЕНО."); add("THE RIFTS ARE CLOSING.","РОЗЛОМИ ЗАКРИВАЮТЬСЯ.");
        add("THE INVASION IS OVER.","ВТОРГНЕННЯ ЗУПИНЕНО."); add("HUMANITY HAS A FUTURE AGAIN.","У ЛЮДСТВА ЗНОВУ Є МАЙБУТНЄ.");
        add("MONSTERS DEFEATED: ","ВОРОГІВ ЗНИЩЕНО: "); add("PRESS FIRE FOR MAIN MENU","5 — ГОЛОВНЕ МЕНЮ");
        add("ENEMIES: ","ВОРОГИ: "); add("ENEMIES ","ВОРОГИ "); add("INF","∞");
        add("Forward / back","Уперед / назад"); add("Turn left / right","Поворот ліворуч / праворуч"); add("Strafe left / right","Крок убік");
        add("Fire & dismember","Вогонь"); add("Prev weapon","Попередня зброя"); add("Next weapon","Наступна зброя");
        add("Next level (when clear)","Наступний рівень"); add("Level map (toggle)","Карта рівня"); add("Jump","Стрибок"); add("Pause menu","Меню паузи");
        add("TIP: aim at the enemy and fire;","Цільтесь у ворога та стріляйте;"); add("sever arms & head for bonus kills.","відстрілюйте руки та голову.");
        add("Clear every enemy, then press *.","Знищте всіх і натисніть *."); add("Pause > DEV MODE: god mode, position,","Пауза > режим розробника:");
        add("FPS and coordinates shown at the top.","безсмертя, координати, FPS."); add("PRESS ANY KEY TO RETURN","НАТИСНІТЬ БУДЬ-ЯКУ КЛАВІШУ");
        add("MONG","МОНГ"); add("STRATOS","СТРАТОС"); add("SCORPION","СКОРПІОН"); add("TURRET","ТУРЕЛЬ");
        add("FAUST","ФАУСТ"); add("ZOMBIE","ЗОМБІ"); add("PUNISHER","КАТ"); add("JOKER","ДЖОКЕР");
        add("SKELETON","СКЕЛЕТ"); add("LIONMAN","ЛЕВОЛЮДИНА"); add("VIKING","ВІКІНГ"); add("SARCOPHAGUS","САРКОФАГ");
        add("SARCOPHAGUS GUARDIAN","ОХОРОНЕЦЬ"); add("PHANTOM","ПРИВИД"); add("TIME JUDGE","СУДДЯ ЧАСУ");
        add("RIFLE","ГВИНТІВКА"); add("SUPER SHOTGUN","ДВОСТВОЛКА"); add("VOLCANO","ВУЛКАН"); add("BLADEGUN","ДИСКОМЕТ");
        add("LASER CROSSBOW","ЛАЗЕРНИЙ АРБАЛЕТ"); add("GRENADER","ГРАНАТОМЕТ"); add("MEDKIT","АПТЕЧКА"); add("MEGA HEALTH","МЕГААПТЕЧКА");
        add("BODY ARMOR","БРОНЕЖИЛЕТ"); add("HELMET","ШОЛОМ"); add("AMMO PACK","НАБОЇ"); add("RED CARD","ЧЕРВОНА КАРТКА");
        add("GREEN CARD","ЗЕЛЕНА КАРТКА"); add("GOLD KEY","ЗОЛОТИЙ КЛЮЧ"); add("ITEM","ПРЕДМЕТ");
        add("OUT OF AMMO","НЕМАЄ НАБОЇВ"); add("YOU DIED! PRESS FIRE TO RESTART","ВИ ЗАГИНУЛИ! 5 — СПОЧАТКУ");
        add("SECTOR CLEAR! PRESS * FOR NEXT LEVEL","СЕКТОР ЗАЧИЩЕНО! * — ДАЛІ"); add("TIME JUDGE DEFEATED","СУДДЮ ЧАСУ ПЕРЕМОЖЕНО");
        add("HEART HIT","СЕРЦЕ УРАЖЕНО"); add("STATUE HIT","СТАТУЮ УРАЖЕНО"); add("SHOOT THE GUARDIAN","СТРІЛЯЙТЕ В ОХОРОНЦЯ");
        add("STATUE DESTROYED","СТАТУЮ ЗНИЩЕНО"); add("SHOOT THE HEART","СТРІЛЯЙТЕ В СЕРЦЕ"); add("SHOOT THE STATUE","СТРІЛЯЙТЕ В СТАТУЮ");
        add("JUDGE STUNNED - SHOOT HEART","СУДДЮ ОГЛУШЕНО — СТРІЛЯЙТЕ В СЕРЦЕ"); add("JUDGE RECOVERED - STUN AGAIN","СУДДЯ ОТЯМИВСЯ — ОГЛУШІТЬ ЗНОВУ");
        add("LURE SARCOPHAGUS INTO FAN","ЗАМАНІТЬ САРКОФАГ У ВЕНТИЛЯТОР"); add("LURE PHANTOM INTO LIGHT","ЗАМАНІТЬ ПРИВИДА У СВІТЛО");
        add("RIGHT ARM SEVERED!","ПРАВУ РУКУ ВІДІРВАНО!"); add("LEFT ARM SEVERED!","ЛІВУ РУКУ ВІДІРВАНО!"); add("HEAD SEVERED!","ГОЛОВУ ВІДІРВАНО!");
        add("LIGHT OPEN - LURE PHANTOM","СВІТЛО ВІДКРИТЕ — ЗАМАНІТЬ ПРИВИДА"); add("SWITCH ALREADY ON","ПЕРЕМИКАЧ УЖЕ УВІМКНЕНО");
        add("FAN ON - LURE BOSS INTO FAN","ВЕНТИЛЯТОР ПРАЦЮЄ — ЗАМАНІТЬ БОСА"); add("FAN OFF","ВЕНТИЛЯТОР ВИМКНЕНО");
        add("CLEAR ALL ENEMIES FIRST","СПОЧАТКУ ЗНИЩТЕ ВСІХ ВОРОГІВ"); add("PHANTOM DEFEATED","ПРИВИДА ПЕРЕМОЖЕНО");
        add("SARCOPHAGUS DEFEATED","САРКОФАГА ПЕРЕМОЖЕНО"); add("NEED GREEN CARD","ПОТРІБНА ЗЕЛЕНА КАРТКА");
        add("NEED RED CARD","ПОТРІБНА ЧЕРВОНА КАРТКА"); add("NEED GOLD KEY","ПОТРІБЕН ЗОЛОТИЙ КЛЮЧ");
        add("PRESS * TO STOP FAN","* — ЗУПИНИТИ ВЕНТИЛЯТОР"); add("PRESS * TO START FAN","* — УВІМКНУТИ ВЕНТИЛЯТОР");
    }
    private Localization() {}
    private static void add(String en, String value) { uk.put(en, value); }
    public static int getLanguage() { return language; }
    public static void setLanguage(int value) { language = value == UKRAINIAN ? UKRAINIAN : ENGLISH; }
    public static String tr(String text) {
        if (text == null || language == ENGLISH) return text;
        String found = (String)uk.get(text);
        if (found != null) return found;
        if (text.startsWith("GOT ")) return "ОТРИМАНО: " + tr(text.substring(4));
        int separator = text.indexOf(": ");
        if (separator > 0) {
            String left = text.substring(0, separator), right = text.substring(separator + 2);
            if (uk.get(left) != null && uk.get(right) != null) return tr(left) + ": " + tr(right);
        }
        if (text.startsWith("SWITCH ")) return "ПЕРЕМИКАЧ " + text.substring(7);
        return text;
    }
    public static String levelName(int i, String fallback) { return language == UKRAINIAN ? levels[i] : fallback; }
    public static String[] briefing(int i) { return language == UKRAINIAN ? briefs[i] : GameWorld.LEVEL_BRIEFINGS[i]; }
}
