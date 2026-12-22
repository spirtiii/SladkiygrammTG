package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram 7.0, «Найди мне»: разбирает запрос человеческими словами. «Фото с собакой от Саши за март» — это
 * вид (фото), о чём (собака и всё, что про собак), кто (Саша) и когда (март). Чистая логика, без Android.
 */
public class SladkiyFindQuery {

    public static final int ANY = 0, PHOTO = 1, VIDEO = 2, ROUND = 3, VOICE = 4, MUSIC = 5, FILE = 6, LINK = 7, ADDRESS = 8, PHONE = 9, CARD = 10, MONEY = 11, EMAIL = 12;
    private static final String[] TYPE_NAMES = {"", "фото", "видео", "кружок", "голосовое", "музыка", "файл", "ссылка", "адрес", "телефон", "номер карты", "сумма", "почта"};

    /** О чём: одно слово запроса и всё близкое к нему. */
    public static class Topic {
        public final String word;
        final Set<String> exact = new HashSet<>(), near = new HashSet<>();
        public final Set<String> labels = new HashSet<>(); // что должна увидеть на фото распознавалка
        /** Похоже на имя: «номер карты Димы». Подойдёт и упоминание, и переписка с этим человеком. */
        public boolean name;

        Topic(String word) {
            this.word = word;
        }
    }

    public int type = ANY;
    public final ArrayList<Topic> topics = new ArrayList<>();
    /** «от Саши» — кто написал, «с Сашей» — с кем переписка. Основы имён, сами люди ищутся потом. */
    public final ArrayList<String> from = new ArrayList<>(), with = new ArrayList<>();
    public boolean mine;
    public int since, until; // секунды, 0 — без границы
    private String when;

    // ===================== словарь =====================

    /**
     * «слова запроса ; что ещё об этом же ; что видно на фото». Запрос с любым из первых слов ищет и вторые,
     * со звёздочкой — начало слова, без неё — слово в любом падеже.
     */
    private static final String[] THEMES = {
            "собака пес щенок псина; щенк* собач* хаски овчарк* корги такса шпиц лабрадор йорк мопс поводок ошейник; Dog,Dalmatian,Basset hound,Cairn terrier,Shetland sheepdog,Boxer,Cavalier",
            "кот кошка котенок; котен* котик* котя* кошач* киса мурлы* мяу лоток; Cat,Ragdoll,Himalayan,Pixie-bob,Sphynx",
            "животное питомец зверь; собак* кош* кот хомяк* попуга* черепах* кролик*; Pet,Dog,Cat,Bird,Horse,Gerbil,Turtle,Bear,Herd,Cattle,Penguin,Duck",
            "птица; попуга* голуб* ворон* сова утк*; Bird,Duck,Penguin,Waterfowl",
            "лошадь конь; лошад* конюшн*; Horse,Bridle,Rein,Polo",
            "машина автомобиль авто тачка; бмв мерс* тойот* лада шин* гараж* парковк* бензин*; Car,Vehicle,Van,Bumper,Windshield,Wheel,Tire,Odometer",
            "мотоцикл мото; байк* скутер*; Motorcycle", "велосипед велик; велик* самокат*; Bicycle,Cycling,Unicycle",
            "самолет аэропорт рейс; самолет* посадочн* вылет* багаж* регистрац* билет*; Airplane,Airliner,Aircraft,Aviation",
            "поезд электричка вокзал; поезд* ржд плацкарт* купе вагон* билет*; Train,Track",
            "билет; билет* посадочн* бронь бронир* рейс* место;", "отель гостиница жилье; отел* гостиниц* airbnb апарт* бронь заселен* хостел*; Bedroom,Vacation",
            "отпуск отдых путешествие поездка; отпуск* путевк* тур отел* море пляж* чемодан* виза; Vacation,Beach,Backpacking,Camping",
            "море пляж океан; море пляж* купа* волн* загора* берег*; Beach,Sand,Surfing,Surfboard,Swimwear,Pier,Snorkeling,Underwater,Sailboat,Reef",
            "горы гора; горы вершин* поход* перевал* эльбрус*; Mountain,Cliff,Canyon,Glacier,Volcano",
            "лес природа; лес грибы палатк* поход* шашлык*; Forest,Jungle,Plant,Branch,Lake,River,Field,Waterfall,Prairie,Swamp,Garden",
            "озеро река вода; озер* рыбалк* лодк*; Lake,River,Boat,Fishing,Waterfall,Canoe,Kayak",
            "закат рассвет небо; закат* рассвет* неб* облак*; Sunset,Sky,Rainbow,Aurora,Storm,Fog,Lightning,Moon,Star",
            "снег зима; снег* снеж* сугроб* мороз* лыж* каток; Ice,Icicle,Sled,Sledding,Skiing,Snowboarding,Glacier",
            "елка новый новогодний; елк* новогод* дед мороз гирлянд* оливье мандарин*; Christmas,Santa claus,Wreath,Sparkler,Fireworks",
            "цветы цветок букет; цвет букет* роза тюльпан* пион*; Flower,Petal,Flowerpot,Flora,Plant",
            "еда ужин обед завтрак; вкусн* готовл* суп салат* паст* пицц* шашлык* рецепт*; Food,Meal,Lunch,Supper,Cuisine,Fast food,Pizza,Sushi,Hot dog,Cheeseburger,Bento,Couscous,Vegetable,Fruit,Bread,Pho,Eating",
            "рецепт готовить; рецепт* ингредиент* духовк* грамм* ложк* запека* варить жарить тест*; Food,Cookware and bakeware,Baking,Menu",
            "пицца; пицц* доставк* додо; Pizza", "суши роллы; суши ролл*; Sushi", "торт пирог сладкое десерт; торт* пирог* пирож* десерт* печень* конфет* шоколад*; Cake,Pie,Icing,Cookie,Gelato,Baking",
            "кофе; кофе* капучин* латте; Coffee,Cappuccino,Cup", "ресторан кафе бар; ресторан* кафе бар столик* меню бронь; Menu,Bar,Cuisine,Wine,Tableware",
            "алкоголь вино пиво; вино пив* шампанск* коктейл*; Wine,Alcohol,Bar",
            "чек квитанция оплата; чек чеки оплат* квитанц* счет перевел* оплач*; Receipt,Paper",
            "деньги долг; деньг* долг* верни вернешь вернул* занял* перевел* переведи зарплат* аванс*; Money,Receipt",
            "документ договор паспорт справка; договор* паспорт* справк* снилс инн полис* заявлен* подпис* скан*; Passport,Paper,Receipt",
            "скриншот скрин; скрин*; Screenshot,Web page",
            "ребенок дети малыш сын дочь; ребен* дети детей детск* малыш* сын дочк* садик* коляск*; Baby,Playground,Toy,Child",
            "семья родители мама папа; семь* родител* бабушк* дедушк* мама папа; Grandparent,Community",
            "друзья компания тусовка вечеринка; тусов* вечерин* друзья собира* посидели; Party,Crowd,Fun,Nightclub,Community,Crew,Team",
            "свадьба; свадьб* загс невест* жених* кольц*; Marriage,Bride,Groom,Gown,Veil,Ring",
            "рождение др подарок праздник; рожден* подар* поздравля* праздн* юбилей* торт*; Cake,Balloon,Party,Event",
            "концерт музыка группа; концерт* фестивал* билет* сцен*; Concert,Musician,Singer,Musical instrument,Piano,Deejay,Nightclub",
            "селфи лицо; селфи; Selfie,Smile,Beard,Hair,Glasses,Sunglasses,Person,Moustache",
            "одежда платье куртка кроссовки обувь; плать* куртк* кроссовк* размер* джинс* футболк* пальто ботин*; Dress,Jacket,Shoe,Sneakers,Jeans,Outerwear,Shorts,Hat,Cap,Scarf,Blazer,Denim,Tights,Leggings",
            "ремонт; ремонт* плитк* обои обоев краск* штукатур* ламинат* сантехн* розетк* леруа мастер* смет* шпакл*; Construction,Tile,Brick,Wall,Bathroom,Cabinetry",
            "квартира дом комната; квартир* дом комнат* аренд* ипотек* съем* хозяйк* метраж* этаж*; Room,Building,Bedroom,Kitchen,Bathroom,Couch,Roof",
            "мебель диван стол шкаф; мебел* диван* шкаф* кроват* икеа матрас* стул*; Couch,Chair,Desk,Shelf,Loveseat,Drawer,Bunk bed,Cabinetry",
            "работа проект; работ* проект* дедлайн* задач* отчет* начальник* созвон* клиент*; Presentation,Desk,Whiteboard,Computer",
            "встреча созвон; встреч* встретим* созвон* собер* zoom подъед* приед*;",
            "учеба школа универ экзамен домашка; учеб* школ* универ* экзамен* домашк* дз конспект* лекци* препод* зачет* курсов*; School,Class,Blackboard,Whiteboard,Graduation",
            "врач больница анализы лекарство; врач* доктор* больниц* поликлиник* анализ* таблет* лекарств* аптек* температур* клиник* стоматолог* зуб*;",
            "спорт зал тренировка; спорт* зал тренировк* тренер* абонемент* бег пробежк*; Sports,Muscle,Gymnastics,Running,Marathon,Competition",
            "футбол матч; футбол* матч* гол стадион*; Soccer,Stadium,Pitch",
            "игра игры; игр* стим steam пс ps5 катк* раст дота кс майнкрафт*;", "фильм кино сериал; фильм* кино сериал* посмотр* нетфликс* кинопоиск*; Television,Poster",
            "книга; книг* читать прочита* литрес автор*; Newspaper,Paper", "песня трек; песн* трек* плейлист* альбом*;",
            "телефон ноутбук компьютер техника; ноут* комп* айфон* iphone зарядк* монитор* видеокарт*; Computer,Mobile phone,Television",
            "вайфай wifi интернет; вайфай* wifi wi-fi интернет* роутер* пароль*;", "пароль логин; пароль* логин* password login;",
            "магазин покупка заказ доставка посылка; заказ* доставк* посылк* озон ozon вб вайлдберриз* wildberries купить курьер* трек-номер самовывоз*; Product,Receipt",
            "город улица; город* улиц* центр* площад*; Building,Skyscraper,Skyline,Tower,Road,Bridge,Palace,Cathedral,Church,Monument,Castle,Infrastructure",
            "церковь храм; храм* церк* собор* мечет*; Church,Cathedral,Temple,Mosque", "музей выставка; музе* выставк* галере*; Museum,Statue,Monument,Ruins",
            "тату татуировка; тату* эскиз*; Tattoo", "маникюр ногти; маникюр* ногт* гель; Nail,Hand", "волосы стрижка прическа; стриж* прическ* барбер* парикмах* окраш*; Hair,Bangs,Beard",
            "салют фейерверк; салют* фейерверк*; Fireworks,Sparkler", "костер огонь шашлык; костер* шашлык* мангал* огонь; Bonfire,Fire,Picnic,Camping",
            "мем прикол шутка; мем* прикол* ахах* хаха* ору; Comics,Cartoon", "любовь; люблю любим* скуча* сердц*; Love,Heart",
            "ссора обида; обид* прости* извин* злюсь ссор*;", "погода; погод* дожд* градус* жара холодно;", "игрушка; игрушк* лего; Toy,Stuffed toy,Plush,Lego",
            "лодка корабль яхта; лодк* корабл* яхт* катер*; Boat,Speedboat,Sailboat,Shipwreck,Skiff,Lighthouse", "дача огород; дач* огород* урожай* грядк* теплиц*; Garden,Farm,Barn,Vegetable,Field",
    };

    private static final HashSet<String> STOP = new HashSet<>(Arrays.asList(("найди найти поищи ищу покажи где то тот та те это эта эти этот как какой какая какое какие который которая которое которые которую что чтоб чтобы кто "
            + "в во на с со у к ко по о об обо от из за для и или а но не ни мне меня мы нам нас ты он она они оно ему ей его ее их мой моя мое мои про был была было были есть "
            + "скинул скинула скинули скидывал скидывала кидал кидала кинул кинула прислал прислала присылал присылала отправил отправила отправлял отправляла писал писала написал написала говорил говорила сказал сказала дал дала давал давала "
            + "сообщение сообщения переписка стоит стоил стоила стоило стоят пожалуйста плиз там тут еще уже все всё весь самый тогда когда").split(" ")));

    /** Короткое имя → как человек может быть записан. */
    private static final String[] NAMES = {"саш александр алекс саня шур", "сан александр саш", "леш алекс алеш лех", "лех алекс леш", "дим дмитр димон", "мит дмитр", "сереж серг серег", "серег серг сереж",
            "маш мар", "наст анаст", "кат екатер катюш", "лен елен ален", "ол ольг оля", "тан тать танюш", "наташ натал", "юл юлия", "жен евген", "миш михаил", "вов владим володь", "кол никол", "паш павел",
            "ван иван", "пет петр", "ир ирин", "свет светлан", "гош георг егор", "рит маргарит", "даш дар", "вик виктор", "вит виктор витал", "ксюш ксен", "кост констант", "ром роман", "тем артем", "тёма артем", "макс максим",
            "слав вячеслав станислав ярослав", "стас станислав", "ан анн анют", "анд андре", "мам мамоч мамул", "пап папоч папул", "баб бабуш", "никит никита", "ник никол никит", "илюш илья", "гал галин", "люб любов", "над надежд", "вал валент", "полин пол", "соф софь", "лиз елизав", "вер вероник"};

    private static final String[] MONTHS = {"январ", "феврал", "март", "апрел", "ма", "июн", "июл", "август", "сентябр", "октябр", "ноябр", "декабр"};
    private static final String[] MONTH_NAMES = {"январь", "февраль", "март", "апрель", "май", "июнь", "июль", "август", "сентябрь", "октябрь", "ноябрь", "декабрь"};

    private static final class Theme {
        final ArrayList<String> ask = new ArrayList<>(), words = new ArrayList<>(), labels = new ArrayList<>();
    }

    private static ArrayList<Theme> themes;

    private static synchronized ArrayList<Theme> themes() {
        if (themes != null) return themes;
        ArrayList<Theme> out = new ArrayList<>();
        for (String line : THEMES) {
            String[] p = line.split(";", -1);
            Theme t = new Theme();
            for (String w : p[0].trim().split("\\s+")) t.ask.add(stem(w));
            for (String w : p[1].trim().split("\\s+")) if (!w.isEmpty()) t.words.add(w.endsWith("*") ? w : stem(w));
            if (p.length > 2) for (String l : p[2].split(",")) if (!l.trim().isEmpty()) t.labels.add(l.trim());
            out.add(t);
        }
        return themes = out;
    }

    // ===================== слова =====================

    private static final String[] ENDINGS = {"иями", "ями", "ами", "ией", "иям", "ием", "иях", "ого", "его", "ому", "ему", "ыми", "ими", "ая", "яя", "ое", "ее", "ые", "ие", "ый", "ий", "ой", "ей", "ую", "юю",
            "ах", "ях", "ам", "ям", "ом", "ем", "ов", "ев", "ия", "ью", "ию", "ии", "а", "я", "о", "е", "у", "ю", "ы", "и", "ь", "й"};

    public static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    /** Слово без окончания: «собаками» → «собак». */
    public static String stem(String word) {
        String w = normalize(word);
        for (String e : ENDINGS) {
            if (w.endsWith(e) && w.length() - e.length() >= 3) return w.substring(0, w.length() - e.length());
        }
        return w;
    }

    public static List<String> words(String text) {
        ArrayList<String> out = new ArrayList<>();
        int start = -1;
        String s = normalize(text);
        for (int i = 0; i <= s.length(); i++) {
            boolean letter = i < s.length() && Character.isLetterOrDigit(s.charAt(i));
            if (letter && start < 0) start = i;
            if (!letter && start >= 0) {
                out.add(s.substring(start, i));
                start = -1;
            }
        }
        return out;
    }

    private static int typeOf(String w) {
        String s = stem(w);
        if (w.startsWith("фото") || w.startsWith("фотк") || s.equals("картинк") || s.equals("снимок") || s.equals("снимк") || s.equals("скриншот") || s.equals("скрин") || s.equals("селф") || w.equals("селфи")) return PHOTO;
        if (w.startsWith("видео") && !w.startsWith("видеокарт") || w.startsWith("видос") || s.equals("ролик")) return VIDEO;
        if (s.equals("кружок") || s.equals("кружк") || s.equals("кружочк") || s.equals("кружочек")) return ROUND;
        if (w.startsWith("голосов") || w.equals("гс") || s.equals("войс")) return VOICE;
        if (s.equals("песн") || s.equals("трек") || w.startsWith("музык")) return MUSIC;
        if (s.equals("файл") || s.equals("документ") || w.equals("pdf") || w.equals("пдф") || w.equals("doc") || s.equals("презентац")) return FILE;
        if (s.equals("ссылк") || s.equals("ссылок") || s.equals("сайт") || s.equals("линк")) return LINK;
        if (s.equals("адрес") || s.equals("локац") || w.startsWith("геопоз") || w.startsWith("геолок")) return ADDRESS;
        if (s.equals("сумм") || w.equals("сколько") || s.equals("цен")) return MONEY;
        if (w.equals("email") || w.equals("имейл") || w.equals("емейл")) return EMAIL;
        return ANY;
    }

    // ===================== разбор =====================

    public static SladkiyFindQuery parse(String text, long nowMillis) {
        SladkiyFindQuery q = new SladkiyFindQuery();
        List<String> words = words(text);
        boolean last = false; // «прошлый», «прошлым»
        boolean[] used = new boolean[words.size()];
        int year = 0;
        for (String w : words) {
            if (w.startsWith("прошл")) last = true;
            if (w.matches("20[1-4]\\d")) year = Integer.parseInt(w);
        }
        for (int i = 0; i < words.size(); i++) {
            if (used[i]) continue;
            String w = words.get(i), next = i + 1 < words.size() ? words.get(i + 1) : "", s = stem(w), ns = stem(next);
            if (q.time(w, next, last, year, nowMillis)) {
                used[i] = true;
                continue;
            }
            if (w.startsWith("прошл") || w.equals("год") || w.equals("году") || w.equals("года")) {
                used[i] = true;
                continue;
            }
            // «номер телефона», «номер карты»
            if (s.equals("номер") || w.equals("номера")) {
                boolean card = ns.equals("карт") || ns.equals("карточк");
                if (card || next.isEmpty() || ns.equals("телефон") || STOP.contains(next)) {
                    q.type = card ? CARD : PHONE;
                    used[i] = true;
                    if (card || ns.equals("телефон")) used[i + 1] = true;
                    continue;
                }
            }
            if (s.equals("реквизит")) {
                q.type = CARD;
                used[i] = true;
                continue;
            }
            if (w.equals("почта") || w.equals("почту")) {
                q.type = EMAIL;
                used[i] = true;
                continue;
            }
            int type = typeOf(w);
            if (type != ANY && (q.type == ANY || type == q.type)) {
                q.type = type;
                used[i] = true;
                // «скриншот» и «селфи» — это ещё и то, что на фото
                if (w.startsWith("скрин") || w.equals("селфи")) q.topic(w);
                continue;
            }
            if (w.equals("от") && next.equals("меня") || w.equals("мои") || w.equals("моя") || w.equals("мое") || w.equals("я")) {
                q.mine = true;
                used[i] = true;
                if (w.equals("от")) used[i + 1] = true;
                continue;
            }
            boolean from = w.equals("от"), with = w.equals("у") || w.equals("с") || w.equals("со");
            if ((from || with) && next.length() > 1 && !STOP.contains(next)) {
                if (from || knownName(next)) {
                    (from ? q.from : q.with).add(next);
                    used[i] = used[i + 1] = true;
                    // «от Саши Петрова» — фамилия с большой буквы
                    if (from && i + 2 < words.size() && words.get(i + 2).matches(".{3,}(ова|ева|ина|ой|ого|ко|а)") && q.surname(text, words.get(i + 2))) {
                        q.from.set(q.from.size() - 1, next + " " + words.get(i + 2));
                        used[i + 2] = true;
                    }
                    continue;
                }
            }
        }
        for (int i = 0; i < words.size(); i++) if (!used[i] && !STOP.contains(words.get(i)) && words.get(i).length() > 1) q.topic(words.get(i));
        if (q.empty()) for (String w : words) q.topic(w);
        return q;
    }

    private boolean surname(String text, String word) {
        int at = normalize(text).indexOf(word);
        return at >= 0 && Character.isUpperCase(text.charAt(at));
    }

    private static boolean knownName(String word) {
        String s = stem(word), cut = nameStem(word);
        for (String line : NAMES) for (String n : line.split(" ")) if (n.length() > 2 ? s.startsWith(n) && s.length() - n.length() <= 2 : cut.equals(n)) return true;
        return false;
    }

    public boolean empty() {
        return type == ANY && topics.isEmpty() && from.isEmpty() && with.isEmpty() && !mine && since == 0 && until == 0;
    }

    /** Имя в запросе не нашлось среди людей — значит, это слово, о чём искать. */
    public void nameIsTopic(String name) {
        from.remove(name);
        with.remove(name);
        topic(name);
    }

    private void topic(String word) {
        String s = stem(word);
        for (Topic t : topics) if (t.exact.contains(s)) return;
        Topic t = new Topic(word);
        t.exact.add(s);
        for (Theme theme : themes()) {
            if (!theme.ask.contains(s)) continue;
            t.near.addAll(theme.ask);
            t.near.addAll(theme.words);
            t.labels.addAll(theme.labels);
        }
        t.near.remove(s);
        t.name = knownName(word);
        topics.add(t);
    }

    private static int seconds(Calendar c) {
        return (int) (c.getTimeInMillis() / 1000);
    }

    private static Calendar day(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private boolean time(String w, String next, boolean last, int year, long now) {
        Calendar c = day(now);
        if (w.equals("сегодня") || w.equals("вчера") || w.equals("позавчера")) {
            c.add(Calendar.DAY_OF_YEAR, w.equals("сегодня") ? 0 : w.equals("вчера") ? -1 : -2);
            range(c, Calendar.DAY_OF_YEAR, 1, w);
            return true;
        }
        if (w.equals("недавно")) {
            c.add(Calendar.DAY_OF_YEAR, -14);
            range(c, Calendar.DAY_OF_YEAR, 15, w);
            return true;
        }
        if (stem(w).equals("недел")) {
            c.setFirstDayOfWeek(Calendar.MONDAY);
            c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
            if (last) c.add(Calendar.WEEK_OF_YEAR, -1);
            range(c, Calendar.WEEK_OF_YEAR, 1, last ? "прошлая неделя" : "эта неделя");
            return true;
        }
        if (stem(w).equals("месяц")) {
            c.set(Calendar.DAY_OF_MONTH, 1);
            if (last) c.add(Calendar.MONTH, -1);
            range(c, Calendar.MONTH, 1, last ? "прошлый месяц" : "этот месяц");
            return true;
        }
        for (int m = 0; m < 12; m++) {
            boolean match = m == 4 ? w.equals("май") || w.equals("мая") || w.equals("мае") : w.startsWith(MONTHS[m]) && w.length() <= MONTHS[m].length() + 3;
            if (!match) continue;
            c.set(Calendar.DAY_OF_MONTH, 1);
            int current = c.get(Calendar.MONTH);
            c.set(Calendar.MONTH, m);
            if (year != 0) c.set(Calendar.YEAR, year);
            else if (m > current || last && m == current) c.add(Calendar.YEAR, -1);
            range(c, Calendar.MONTH, 1, MONTH_NAMES[m] + " " + c.get(Calendar.YEAR));
            return true;
        }
        int season = w.equals("зимой") || w.equals("зиму") ? 11 : w.equals("весной") || w.equals("весну") ? 2 : w.equals("летом") || w.equals("лето") ? 5 : w.equals("осенью") || w.equals("осень") ? 8 : -1;
        if (season >= 0) {
            c.set(Calendar.DAY_OF_MONTH, 1);
            c.set(Calendar.MONTH, season);
            if (year != 0) c.set(Calendar.YEAR, season == 11 ? year - 1 : year);
            else {
                if (c.getTimeInMillis() > now) c.add(Calendar.YEAR, -1);
                Calendar end = (Calendar) c.clone();
                end.add(Calendar.MONTH, 3);
                if (last && end.getTimeInMillis() > now) c.add(Calendar.YEAR, -1);
            }
            range(c, Calendar.MONTH, 3, w.replace("зиму", "зимой").replace("весну", "весной").replace("лето", "летом").replace("летомм", "летом") + " " + (year != 0 ? year : c.get(Calendar.YEAR)));
            return true;
        }
        if (w.matches("20[1-4]\\d") || last && (w.equals("год") || w.equals("году"))) {
            if (since != 0) return true; // год уже учтён вместе с месяцем
            c.set(Calendar.DAY_OF_YEAR, 1);
            c.set(Calendar.YEAR, year != 0 ? year : c.get(Calendar.YEAR) - 1);
            range(c, Calendar.YEAR, 1, c.get(Calendar.YEAR) + " год");
            return true;
        }
        return false;
    }

    private void range(Calendar from, int field, int amount, String name) {
        since = seconds(from);
        Calendar to = (Calendar) from.clone();
        to.add(field, amount);
        until = seconds(to);
        when = name;
    }

    /** Как понят запрос: «фото · собака · от саши · март 2026». */
    public String describe() {
        ArrayList<String> out = new ArrayList<>();
        if (type != ANY) out.add(TYPE_NAMES[type]);
        for (Topic t : topics) out.add(t.word);
        for (String n : from) out.add("от " + n);
        for (String n : with) out.add("чат с " + n);
        if (mine) out.add("писал ты");
        if (when != null) out.add(when);
        StringBuilder s = new StringBuilder();
        for (String o : out) s.append(s.length() == 0 ? "" : " · ").append(o);
        return s.toString();
    }

    // ===================== сравнение =====================

    /** Насколько текст про эту тему: 2 — само слово, 1 — близкое, 0 — нет. found — слово, которое совпало. */
    public static int match(Topic t, List<String> words, String[] found) {
        int best = 0;
        for (String w : words) {
            if (w.length() < 2) continue;
            String s = stem(w);
            int score = 0;
            if (t.exact.contains(s)) score = 2;
            else {
                for (String e : t.exact) if (e.length() >= 5 && w.startsWith(e) || e.length() >= 4 && s.length() >= 4 && close(e, s)) score = 2;
                if (score == 0 && best == 0) {
                    if (t.near.contains(s)) score = 1;
                    else for (String n : t.near) {
                        if (n.endsWith("*") && w.length() >= n.length() - 1 && w.startsWith(n.substring(0, n.length() - 1))) {
                            score = 1;
                            break;
                        }
                    }
                }
            }
            if (score > best) {
                best = score;
                if (found != null) found[0] = w;
                if (best == 2) return 2;
            }
        }
        return best;
    }

    /** Беглая гласная: «щенок» и «щенк», «носок» и «носк». */
    private static boolean close(String a, String b) {
        String longer = a.length() >= b.length() ? a : b, shorter = longer == a ? b : a;
        if (longer.length() - shorter.length() != 1) return false;
        int n = longer.length();
        char vowel = longer.charAt(n - 2);
        return (vowel == 'о' || vowel == 'е') && longer.charAt(n - 1) == shorter.charAt(shorter.length() - 1)
                && longer.substring(0, n - 2).equals(shorter.substring(0, shorter.length() - 1));
    }

    private static String nameStem(String name) {
        String w = normalize(name);
        while (w.length() > 2 && "аяоеуюыиьй".indexOf(w.charAt(w.length() - 1)) >= 0) w = w.substring(0, w.length() - 1);
        if (w.length() > 4 && (w.endsWith("ом") || w.endsWith("ем"))) w = w.substring(0, w.length() - 2);
        return w;
    }

    /** Подходит ли человек с таким именем: «Саши» → «Александр Петров». */
    public static boolean isName(String asked, String name) {
        int space = asked.indexOf(' ');
        if (space > 0) return isName(asked.substring(0, space), name) && isName(asked.substring(space + 1), name);
        String a = nameStem(asked);
        LinkedHashSet<String> variants = new LinkedHashSet<>();
        variants.add(a);
        for (String line : NAMES) {
            String[] n = line.split(" ");
            if (a.equals(n[0])) variants.addAll(Arrays.asList(n));
        }
        for (String w : words(name)) {
            String own = nameStem(w);
            for (String v : variants) if (own.equals(v) || v.length() >= 4 && w.startsWith(v)) return true;
        }
        return false;
    }

    private static final Pattern STREET = Pattern.compile("(?<![\\p{L}])(ул\\.|улиц|просп|пр-т|пр-кт|переул|пер\\.|шоссе|бульвар|наб\\.|набережн|площад|мкр|микрорайон|подъезд|домофон|street|avenue)"),
            HOUSE = Pattern.compile("(?<![\\p{L}])(д\\.? ?\\d|дом \\d|кв\\.? ?\\d|квартира \\d|этаж|к\\. ?\\d|корп|\\d+ ?этаж|\\d)"),
            PHONES = Pattern.compile("(?<!\\d)(?:\\+\\d|8|7)[\\d\\s()\\-]{8,16}\\d(?!\\d)"),
            CARDS = Pattern.compile("(?<!\\d)\\d{4}[ \\-]?\\d{4}[ \\-]?\\d{4}[ \\-]?\\d{4}(?!\\d)"),
            SUMS = Pattern.compile("\\d[\\d .,]*(?:руб|р\\.|р(?![\\p{L}])|₽|т\\.?р|тыс|к(?![\\p{L}])|\\$|€|₸|грн|тенге|долл|евро)"),
            MAILS = Pattern.compile("[\\w.+\\-]+@[\\w\\-]+\\.[a-z]{2,}"),
            URLS = Pattern.compile("(https?://|www\\.|(?<![\\w@.])[\\w\\-]{2,}\\.(ru|com|org|net|io|me|рф|su|app|dev|ua|kz|by)(?![\\w.]))");

    public static boolean isAddress(String text) {
        String s = normalize(text);
        Matcher m = STREET.matcher(s);
        while (m.find()) if (HOUSE.matcher(s.substring(m.end(), Math.min(s.length(), m.end() + 60))).find()) return true;
        return false;
    }

    public static boolean isPhone(String text) {
        Matcher m = PHONES.matcher(text);
        while (m.find()) {
            int digits = m.group().replaceAll("\\D", "").length();
            if (digits >= 10 && digits <= 13) return true;
        }
        return false;
    }

    public static boolean isCard(String text) {
        Matcher m = CARDS.matcher(text);
        while (m.find()) {
            String d = m.group().replaceAll("\\D", "");
            int sum = 0;
            for (int i = 0; i < 16; i++) {
                int n = d.charAt(i) - '0';
                if (i % 2 == 0 && (n *= 2) > 9) n -= 9;
                sum += n;
            }
            if (sum % 10 == 0) return true;
        }
        return false;
    }

    /** Подходит ли текст к виду, который ищется по самому тексту. */
    public static boolean textHasType(int type, String text) {
        switch (type) {
            case ADDRESS: return isAddress(text);
            case PHONE: return isPhone(text);
            case CARD: return isCard(text);
            case MONEY: return SUMS.matcher(normalize(text)).find();
            case EMAIL: return MAILS.matcher(normalize(text)).find();
            case LINK: return URLS.matcher(normalize(text)).find();
            default: return false;
        }
    }
}
