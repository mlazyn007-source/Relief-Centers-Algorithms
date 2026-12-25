import java.util.*;

// ==================== Main ====================

/** مثال تشغيلي لكل الأجزاء. للوضع التفاعلي: java Main -i */
public class Main {
    public static void main(String[] args) {
        double[][] pts = {{0,0},{2,1},{1,3},{3,2},{20,0},{22,2},{21,4},{23,1},{10,20},{12,21},{11,23},{9,22}};
        List<Model.Area> areas = new ArrayList<>();
        for (int i = 0; i < pts.length; i++) areas.add(new Model.Area(i, pts[i][0], pts[i][1]));

        System.out.println("=== 1) Center placement ===");
        List<Model.Area> bf = CenterPlacement.bruteForce(areas, 3);
        List<Model.Area> dc = CenterPlacement.divideAndConquer(areas, 3);
        System.out.printf("Brute force: %s max distance=%.2f%n", bf, CenterPlacement.cost(areas, bf));
        System.out.printf("Divide&Conquer: %s max distance=%.2f%n", dc, CenterPlacement.cost(areas, dc));

        int[][] resources = {{3,3,3,3}, {8,8,8,8}, {6,6,6,6}};
        List<Model.Center> centers = CenterPlacement.buildCenters(areas, bf, resources);

        // الطلبات في نطاق المركز الأول فقط، فيصبح الباقيان مراكز مساعدة
        List<Model.Request> requests = new ArrayList<>();
        Model.Center c = centers.get(0);
        int[][] needs = {{2,1,2,1}, {1,2,1,2}, {2,2,1,1}, {1,1,1,1}};
        int[] priority = {5, 4, 3, 2}, people = {100, 250, 120, 60};
        int requestCount = Math.min(needs.length, c.served.size());
        for (int i = 0; i < requestCount; i++)
            requests.add(new Model.Request(c.served.get(i), needs[i], priority[i], people[i]));

        System.out.println("\n=== 2) Shortest tour from " + c + " ===");
        List<Model.Area> targets = new ArrayList<>();
        for (Model.Request q : requests) targets.add(q.area);
        List<Model.Area> tour = RoutePlanner.shortestTour(c.location, targets);
        System.out.printf("%s length=%.2f%n", tour, RoutePlanner.length(c.location, tour));

        System.out.println("\n=== 3) Allocation with resources " + Arrays.toString(c.resources) + " ===");
        print("Brute force ", ResourceAllocation.bruteForce(requests, c.resources));
        print("Greedy      ", ResourceAllocation.greedy(requests, c.resources));
        print("Backtracking", ResourceAllocation.backtracking(requests, c.resources));
        print("DP          ", ResourceAllocation.dynamicProgramming(requests, c.resources));

        System.out.println("\n=== 4) Cross-center support ===");
        CrossCenterSupport.Plan plan = CrossCenterSupport.solve(centers, requests);
        plan.shipments.forEach(System.out::println);
        print("Served", plan.served);
        System.out.println("Unserved: " + plan.unserved);

        System.out.println("\n=== Problem 2 ===");
        TextCorrector t = new TextCorrector();
        // درجات الثقة هنا بيانات تجريبية صريحة، وليست قاعدة عامة لطول الكلمة.
        String[] dictionary = {"SEARCH", "SEARCHER", "SEARCHERS", "THE", "THERE",
                "HERE", "ERA", "RE", "A", "IS", "IN"};
        int[] confidence = {50, 70, 90, 40, 60, 35, 25, 15, 10, 20, 20};
        for (int i = 0; i < dictionary.length; i++) t.add(dictionary[i], confidence[i]);

        String text = "SEARCHER?THE?E";
        System.out.println("Text: " + text);
        List<String> auto = t.autoCorrect(text);
        System.out.println("Auto: " + (auto != null ? auto : t.approximate(text)));
        System.out.println("Alternatives:");
        t.generate(text, 5).forEach(s -> System.out.println("  " + s));

        String broken = "ESEARCHER?THE";
        System.out.println("Text: " + broken);
        auto = t.autoCorrect(broken);
        System.out.println(auto != null ? "Auto: " + auto : "Approximate: " + t.approximate(broken));

        if (args.length > 0 && args[0].equals("-i"))
            System.out.println("Your choice: " + t.interactive(text, new Scanner(System.in)));
    }

    private static void print(String name, List<Model.Request> list) {
        System.out.print(name + " value=" + Model.totalValue(list) + " areas=");
        for (Model.Request q : list) System.out.print(q.area + " ");
        System.out.println();
    }
}

// ==================== Model ====================

/** بنى المعطيات المشتركة للمسألة الأولى. */
class Model {
    /** عدد أنواع الموارد: إسعاف، وقود، أدوية، غذاء. */
    public static final int R = 4;

    public static class Area {
        final int id; final double x, y;
        Area(int id, double x, double y) {
            if (!Double.isFinite(x) || !Double.isFinite(y))
                throw new IllegalArgumentException("area coordinates must be finite");
            this.id = id; this.x = x; this.y = y;
        }
        double distance(Area o) { return Math.hypot(x - o.x, y - o.y); }
        public String toString() { return "A" + id; }
    }

    public static class Center {
        final int id;
        final Area location;
        final int[] resources;                          // الموارد المتوفرة
        final List<Area> served = new ArrayList<>();    // المناطق التابعة للمركز
        Center(int id, Area location, int[] resources) {
            if (location == null || resources == null || resources.length != R)
                throw new IllegalArgumentException("center needs a location and exactly 4 resource values");
            for (int amount : resources) if (amount < 0)
                throw new IllegalArgumentException("resource amounts cannot be negative");
            this.id = id; this.location = location; this.resources = resources.clone();
        }
        public String toString() { return "C" + id + "@" + location; }
    }

    public static class Request {
        final Area area;
        final int[] need;          // الكمية المطلوبة من كل مورد
        final int priority;        // درجة الأهمية 1..5
        final int beneficiaries;   // عدد المستفيدين
        Request(Area area, int[] need, int priority, int beneficiaries) {
            if (area == null || need == null || need.length != R)
                throw new IllegalArgumentException("request needs an area and exactly 4 resource values");
            for (int amount : need) if (amount < 0)
                throw new IllegalArgumentException("resource needs cannot be negative");
            if (priority < 0 || beneficiaries < 0)
                throw new IllegalArgumentException("priority and beneficiaries cannot be negative");
            this.area = area; this.need = need.clone();
            this.priority = priority; this.beneficiaries = beneficiaries;
        }
        /** قيمة تلبية الطلب = الأهمية × عدد المستفيدين. */
        long value() { return (long) priority * beneficiaries; }
        public String toString() {
            return area + Arrays.toString(need) + " p=" + priority + " b=" + beneficiaries;
        }
    }

    static boolean fits(int[] need, int[] left) {
        if (need == null || left == null || need.length != R || left.length != R)
            throw new IllegalArgumentException("resource arrays must contain exactly 4 values");
        for (int r = 0; r < R; r++) if (need[r] > left[r]) return false;
        return true;
    }

    static void use(int[] left, int[] need, int sign) {
        for (int r = 0; r < R; r++) left[r] -= sign * need[r];
    }

    static long totalValue(List<Request> list) {
        long s = 0;
        for (Request q : list) s += q.value();
        return s;
    }
}

// ==================== CenterPlacement ====================

/**
 * أولاً: توزيع k مركز على n منطقة.
 * معيار الأمثلية: تصغير أكبر مسافة بين أي منطقة وأقرب مركز لها (أسرع تخديم لأبعد منطقة).
 */
class CenterPlacement {

    /** أكبر مسافة بين منطقة وأقرب مركز. O(n*k) */
    public static double cost(List<Model.Area> areas, List<Model.Area> centers) {
        if (areas == null || centers == null) throw new IllegalArgumentException("areas/centers cannot be null");
        if (!areas.isEmpty() && centers.isEmpty()) return Double.POSITIVE_INFINITY;
        double worst = 0;
        for (Model.Area a : areas) {
            double best = Double.MAX_VALUE;
            for (Model.Area c : centers) best = Math.min(best, a.distance(c));
            worst = Math.max(worst, best);
        }
        return worst;
    }

    // ---------------- Brute Force (حل أمثل) ----------------
    // T(n,k) = C(n,k) * n*k  ->  O(C(n,k) * n * k)
    public static List<Model.Area> bruteForce(List<Model.Area> areas, int k) {
        if (areas == null) throw new IllegalArgumentException("areas cannot be null");
        if (k < 0) throw new IllegalArgumentException("k cannot be negative");
        k = Math.min(k, areas.size());
        List<Model.Area> best = new ArrayList<>();
        double[] bestCost = {Double.MAX_VALUE};
        combine(areas, k, 0, new ArrayList<>(), best, bestCost);
        return best;
    }

    private static void combine(List<Model.Area> areas, int k, int start,
                                List<Model.Area> cur, List<Model.Area> best, double[] bestCost) {
        if (cur.size() == k) {
            double c = cost(areas, cur);
            if (c < bestCost[0]) {
                bestCost[0] = c;
                best.clear();
                best.addAll(cur);
            }
            return;
        }
        // نتوقف إذا لم يبق عدد كاف من المناطق لإكمال التركيبة
        for (int i = start; i <= areas.size() - (k - cur.size()); i++) {
            cur.add(areas.get(i));
            combine(areas, k, i + 1, cur, best, bestCost);
            cur.remove(cur.size() - 1);
        }
    }

    // ---------------- Divide & Conquer (حل تقريبي) ----------------
    // T(n,k) = 2T(n/2,k/2) + O(n log n),  T(m,1) = O(m^2)
    // الناتج: O(n log n log k + n^2/k)، وأسوأ حالة (k=1): O(n^2)
    public static List<Model.Area> divideAndConquer(List<Model.Area> areas, int k) {
        if (areas == null) throw new IllegalArgumentException("areas cannot be null");
        if (k < 0) throw new IllegalArgumentException("k cannot be negative");
        List<Model.Area> result = new ArrayList<>();
        int actualK = Math.min(k, areas.size());
        if (actualK == 0) return result;
        divide(new ArrayList<>(areas), actualK, result);
        return result;
    }

    private static void divide(List<Model.Area> group, int k, List<Model.Area> result) {
        if (k == 1) {
            result.add(oneCenter(group));
            return;
        }
        // نقسم حسب البعد الأكثر امتداداً
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Model.Area a : group) {
            minX = Math.min(minX, a.x); maxX = Math.max(maxX, a.x);
            minY = Math.min(minY, a.y); maxY = Math.max(maxY, a.y);
        }
        if (maxX - minX >= maxY - minY) group.sort(Comparator.comparingDouble(a -> a.x));
        else group.sort(Comparator.comparingDouble(a -> a.y));

        int k1 = k / 2;
        int cut = (int) ((long) group.size() * k1 / k);   // تقسيم متناسب مع عدد المراكز
        divide(new ArrayList<>(group.subList(0, cut)), k1, result);
        divide(new ArrayList<>(group.subList(cut, group.size())), k - k1, result);
    }

    /** أفضل موقع لمركز واحد ضمن المجموعة. O(m^2) */
    private static Model.Area oneCenter(List<Model.Area> group) {
        Model.Area best = null;
        double bestCost = Double.MAX_VALUE;
        for (Model.Area c : group) {
            double worst = 0;
            for (Model.Area a : group) worst = Math.max(worst, c.distance(a));
            if (worst < bestCost) { bestCost = worst; best = c; }
        }
        return best;
    }

    /** إنشاء المراكز وإسناد كل منطقة لأقرب مركز. O(n*k) */
    public static List<Model.Center> buildCenters(List<Model.Area> areas,
                                                  List<Model.Area> sites, int[][] resources) {
        if (areas == null || sites == null || resources == null)
            throw new IllegalArgumentException("areas, sites and resources cannot be null");
        if (sites.isEmpty()) throw new IllegalArgumentException("at least one center site is required");
        if (resources.length != sites.size())
            throw new IllegalArgumentException("one resource row is required for each center");
        List<Model.Center> centers = new ArrayList<>();
        for (int i = 0; i < sites.size(); i++)
            centers.add(new Model.Center(i, sites.get(i), resources[i]));
        for (Model.Area a : areas) {
            Model.Center nearest = centers.get(0);
            for (Model.Center c : centers)
                if (a.distance(c.location) < a.distance(nearest.location)) nearest = c;
            nearest.served.add(a);
        }
        return centers;
    }
}

// ==================== RoutePlanner ====================

/**
 * ثانياً: أقصر جولة تبدأ من المركز، تزور كل المناطق المتضررة مرة واحدة، وتعود إليه (TSP).
 */
class RoutePlanner {
    public static final int EXACT_LIMIT = 11;

    public static double length(Model.Area start, List<Model.Area> order) {
        if (start == null || order == null) throw new IllegalArgumentException("start/order cannot be null");
        double d = 0;
        Model.Area prev = start;
        for (Model.Area a : order) { d += prev.distance(a); prev = a; }
        return d + prev.distance(start);
    }

    /** حل أمثل للأعداد الصغيرة، وتقريبي للكبيرة. المنطقة التي يقع فيها المركز محسوبة مزارة عند البداية. */
    public static List<Model.Area> shortestTour(Model.Area start, List<Model.Area> targets) {
        if (start == null || targets == null) throw new IllegalArgumentException("start/targets cannot be null");
        List<Model.Area> remaining = new ArrayList<>();
        boolean startAlreadyIncluded = false;
        for (Model.Area area : targets) {
            if (area == null) throw new IllegalArgumentException("targets cannot contain null");
            if (!startAlreadyIncluded && area.x == start.x && area.y == start.y) {
                startAlreadyIncluded = true;
                continue;
            }
            remaining.add(area);
        }
        return remaining.size() <= EXACT_LIMIT ? exact(start, remaining) : approximate(start, remaining);
    }

    // ---------------- حل أمثل: Backtracking مع تقليم ----------------
    // أسوأ حالة O(n!)
    public static List<Model.Area> exact(Model.Area start, List<Model.Area> targets) {
        if (start == null || targets == null) throw new IllegalArgumentException("start/targets cannot be null");
        List<Model.Area> best = new ArrayList<>(approximate(start, targets)); // حد أعلى ابتدائي
        double[] bestLen = {length(start, best)};
        search(start, start, targets, new boolean[targets.size()], new ArrayList<>(), 0, best, bestLen);
        return best;
    }

    private static void search(Model.Area start, Model.Area last, List<Model.Area> targets,
                               boolean[] used, List<Model.Area> path, double len,
                               List<Model.Area> best, double[] bestLen) {
        if (len + last.distance(start) >= bestLen[0]) return; // لا يمكن لهذا المسار أن يتحسن
        if (path.size() == targets.size()) {
            bestLen[0] = len + last.distance(start);
            best.clear();
            best.addAll(path);
            return;
        }
        for (int i = 0; i < targets.size(); i++) {
            if (used[i]) continue;
            used[i] = true;
            path.add(targets.get(i));
            search(start, targets.get(i), targets, used, path,
                    len + last.distance(targets.get(i)), best, bestLen);
            path.remove(path.size() - 1);
            used[i] = false;
        }
    }

    // ---------------- حل تقريبي: أقرب جار ثم تحسين 2-opt ----------------
    // أقرب جار O(n^2)، وكل مرور من 2-opt كلفته O(n^2)
    public static List<Model.Area> approximate(Model.Area start, List<Model.Area> targets) {
        if (start == null || targets == null) throw new IllegalArgumentException("start/targets cannot be null");
        List<Model.Area> remaining = new ArrayList<>(targets);
        List<Model.Area> tour = new ArrayList<>();
        Model.Area cur = start;
        while (!remaining.isEmpty()) {
            int best = 0;
            for (int i = 1; i < remaining.size(); i++)
                if (cur.distance(remaining.get(i)) < cur.distance(remaining.get(best))) best = i;
            cur = remaining.remove(best);
            tour.add(cur);
        }
        // 2-opt: في كل مرور نبحث عن أفضل تبديل واحد ثم نعكس الجزء المناسب.
        // كلفة المرور O(n^2)، وعدد المرورّات p يعتمد على مقدار التحسن.
        boolean improved = true;
        while (improved) {
            improved = false;
            double bestGain = 1e-9;
            int bestI = -1, bestJ = -1;
            for (int i = 0; i < tour.size() - 1; i++) {
                for (int j = i + 1; j < tour.size(); j++) {
                    Model.Area a = i == 0 ? start : tour.get(i - 1);
                    Model.Area b = tour.get(i), c = tour.get(j);
                    Model.Area d = j == tour.size() - 1 ? start : tour.get(j + 1);
                    double oldEdges = a.distance(b) + c.distance(d);
                    double newEdges = a.distance(c) + b.distance(d);
                    double gain = oldEdges - newEdges;
                    if (gain > bestGain) {
                        bestGain = gain;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }
            if (bestI >= 0) {
                Collections.reverse(tour.subList(bestI, bestJ + 1));
                improved = true;
            }
        }
        return tour;
    }
}

// ==================== ResourceAllocation ====================

/**
 * ثالثاً: اختيار الطلبات التي يلبيها المركز ضمن موارده.
 * الفرضية: الطلب يلبى كاملاً أو لا يلبى (0/1 Knapsack بأربعة قيود).
 */
class ResourceAllocation {

    private static void validateInput(List<Model.Request> reqs, int[] capacity) {
        if (reqs == null || capacity == null || capacity.length != Model.R)
            throw new IllegalArgumentException("requests and exactly 4 capacities are required");
        for (int c : capacity) if (c < 0)
            throw new IllegalArgumentException("capacities cannot be negative");
        for (Model.Request q : reqs) if (q == null)
            throw new IllegalArgumentException("requests cannot contain null");
    }

    // ---------------- Brute Force: كل المجموعات الجزئية ----------------
    // O(2^n * n)
    public static List<Model.Request> bruteForce(List<Model.Request> reqs, int[] capacity) {
        validateInput(reqs, capacity);
        if (reqs.size() > 25) throw new IllegalArgumentException("too many requests for brute force");
        List<Model.Request> best = new ArrayList<>();
        enumerate(reqs, capacity, 0, new ArrayList<>(), best);
        return best;
    }

    private static void enumerate(List<Model.Request> reqs, int[] capacity, int i,
                                  List<Model.Request> cur, List<Model.Request> best) {
        if (i == reqs.size()) {
            // نفحص القيود بعد تكوين التوزيع كاملاً
            int[] left = capacity.clone();
            for (Model.Request q : cur) Model.use(left, q.need, 1);
            for (int v : left) if (v < 0) return;
            if (Model.totalValue(cur) > Model.totalValue(best)) {
                best.clear();
                best.addAll(cur);
            }
            return;
        }
        enumerate(reqs, capacity, i + 1, cur, best);
        cur.add(reqs.get(i));
        enumerate(reqs, capacity, i + 1, cur, best);
        cur.remove(cur.size() - 1);
    }

    // ---------------- Greedy: قيمة الطلب مقارنة باستهلاك الموارد ----------------
    // O(n log n) للترتيب، ثم O(4n) لفحص الطلبات؛ حل تقريبي
    public static final Comparator<Model.Request> BY_IMPORTANCE =
            Comparator.<Model.Request>comparingLong(Model.Request::value).reversed()
                    .thenComparing(Comparator.comparingInt((Model.Request q) -> q.priority).reversed());

    /** ترتيب تقريبي حسب قيمة الطلب لكل وحدة استهلاك موارد مطبّعة بالسعة. */
    private static double density(Model.Request q, int[] capacity) {
        double burden = 0;
        for (int r = 0; r < Model.R; r++) {
            if (q.need[r] > 0) burden += (double) q.need[r] / Math.max(1, capacity[r]);
        }
        return burden == 0 ? Double.POSITIVE_INFINITY : q.value() / burden;
    }

    public static List<Model.Request> greedy(List<Model.Request> reqs, int[] capacity) {
        validateInput(reqs, capacity);
        List<Model.Request> sorted = new ArrayList<>(reqs);
        sorted.sort((a, b) -> {
            int byDensity = Double.compare(density(b, capacity), density(a, capacity));
            return byDensity != 0 ? byDensity : Long.compare(b.value(), a.value());
        });
        int[] left = capacity.clone();
        List<Model.Request> chosen = new ArrayList<>();
        for (Model.Request q : sorted) {
            if (Model.fits(q.need, left)) {
                Model.use(left, q.need, 1);
                chosen.add(q);
            }
        }
        return chosen;
    }

    // ---------------- Backtracking مع تقليم ----------------
    // أسوأ حالة O(2^n)
    public static List<Model.Request> backtracking(List<Model.Request> reqs, int[] capacity) {
        validateInput(reqs, capacity);
        List<Model.Request> best = new ArrayList<>();
        long[] bestValue = {0};
        back(reqs, capacity.clone(), 0, 0, Model.totalValue(reqs),
                new ArrayList<>(), best, bestValue);
        return best;
    }

    private static void back(List<Model.Request> reqs, int[] left, int i, long value, long remaining,
                             List<Model.Request> cur, List<Model.Request> best, long[] bestValue) {
        if (value > bestValue[0]) {
            bestValue[0] = value;
            best.clear();
            best.addAll(cur);
        }
        // تقليم: حتى لو أخذنا كل الباقي لن نتجاوز أفضل حل
        if (i == reqs.size() || value + remaining <= bestValue[0]) return;
        Model.Request q = reqs.get(i);
        if (Model.fits(q.need, left)) {     // لا نتجاوز الموارد أبداً
            Model.use(left, q.need, 1);
            cur.add(q);
            back(reqs, left, i + 1, value + q.value(), remaining - q.value(), cur, best, bestValue);
            cur.remove(cur.size() - 1);
            Model.use(left, q.need, -1);    // تراجع
        }
        back(reqs, left, i + 1, value, remaining - q.value(), cur, best, bestValue);
    }

    // ---------------- Dynamic Programming ----------------
    // O(n * (C1+1)(C2+1)(C3+1)(C4+1)) زمناً ومساحة، حل أمثل
    public static List<Model.Request> dynamicProgramming(List<Model.Request> reqs, int[] capacity) {
        validateInput(reqs, capacity);
        if (reqs.isEmpty()) return new ArrayList<>();
        int[] weight = new int[Model.R];
        long states = 1;
        // مصفوفة القرارات + مصفوفة القيم؛ حد الذاكرة هنا محافظ لتجنب نفاد الذاكرة.
        long maxStates = 5_000_000L / reqs.size();
        for (int r = Model.R - 1; r >= 0; r--) {
            weight[r] = (int) states;
            long factor = (long) capacity[r] + 1;
            if (factor <= 0 || states > maxStates / factor)
                throw new IllegalArgumentException("capacities too large for DP; reduce resource units");
            states *= factor;
        }
        int S = (int) states;
        long[] dp = new long[S];
        boolean[][] take = new boolean[reqs.size()][S];
        int[] available = new int[Model.R];

        for (int i = 0; i < reqs.size(); i++) {
            Model.Request q = reqs.get(i);
            boolean individuallyFits = true;
            int offset = 0;
            for (int r = 0; r < Model.R; r++) {
                if (q.need[r] > capacity[r]) individuallyFits = false;
                offset += q.need[r] * weight[r];
            }
            if (!individuallyFits) continue;

            // الحالة s تمثل سعات متاحة قصوى؛ المرور التنازلي يمنع أخذ الطلب مرتين.
            for (int s = S - 1; s >= 0; s--) {
                decode(s, capacity, available);
                if (Model.fits(q.need, available) && dp[s - offset] + q.value() > dp[s]) {
                    dp[s] = dp[s - offset] + q.value();
                    take[i][s] = true;
                }
            }
        }

        // إعادة بناء الحل من آخر طلب إلى الأول.
        List<Model.Request> chosen = new ArrayList<>();
        int state = S - 1;
        for (int i = reqs.size() - 1; i >= 0; i--) {
            if (take[i][state]) {
                chosen.add(reqs.get(i));
                for (int r = 0; r < Model.R; r++) state -= reqs.get(i).need[r] * weight[r];
            }
        }
        return chosen;
    }

    private static void decode(int s, int[] capacity, int[] out) {
        for (int r = Model.R - 1; r >= 0; r--) {
            out[r] = s % (capacity[r] + 1);
            s /= capacity[r] + 1;
        }
    }
}

// ==================== CrossCenterSupport ====================

/**
 * رابعاً: كل مركز يختار طلباته المحلية أولاً، ثم تُستكمل الطلبات المتبقية
 * من المراكز المساعدة التي لا توجد طلبات محلية ضمن نطاقها.
 * يمكن تلبية الطلب من أكثر من مصدر، ولا يلبى إلا إذا تأمنت حاجته كاملة.
 */
class CrossCenterSupport {
    public static final int EXACT_LIMIT = 18;

    public static class Shipment {
        final Model.Center from; final Model.Request to; final int[] amount;
        Shipment(Model.Center from, Model.Request to, int[] amount) {
            this.from = from; this.to = to; this.amount = amount;
        }
        public String toString() {
            return from + " -> " + to.area + " " + Arrays.toString(amount)
                    + String.format(" dist=%.1f", from.location.distance(to.area));
        }
    }

    public static class Plan {
        final List<Model.Request> served = new ArrayList<>();
        final List<Model.Request> unserved = new ArrayList<>();
        final List<Shipment> shipments = new ArrayList<>();
    }

    public static Plan solve(List<Model.Center> centers, List<Model.Request> requests) {
        if (centers == null || requests == null) throw new IllegalArgumentException("centers/requests cannot be null");
        if (centers.isEmpty() && !requests.isEmpty()) throw new IllegalArgumentException("requests exist but there are no centers");
        for (Model.Center c : centers) if (c == null) throw new IllegalArgumentException("centers cannot contain null");
        for (Model.Request q : requests) if (q == null) throw new IllegalArgumentException("requests cannot contain null");
        Plan plan = new Plan();
        Map<Model.Center, int[]> left = new LinkedHashMap<>();
        Map<Model.Request, Model.Center> home = new LinkedHashMap<>();
        List<Model.Center> helpers = new ArrayList<>();
        List<Model.Request> unmet = new ArrayList<>();

        // 1) كل مركز يحل طلبات مناطقه أولاً (DP = أمثل)
        for (Model.Request q : requests) {
            boolean assigned = false;
            for (Model.Center c : centers) if (c.served.contains(q.area)) { assigned = true; break; }
            if (!assigned) plan.unserved.add(q);
        }
        for (Model.Center c : centers) {
            List<Model.Request> own = new ArrayList<>();
            for (Model.Request q : requests)
                if (c.served.contains(q.area)) { own.add(q); home.put(q, c); }
            left.put(c, c.resources.clone());
            if (own.isEmpty()) { helpers.add(c); continue; }
            List<Model.Request> chosen = ResourceAllocation.dynamicProgramming(own, c.resources);
            for (Model.Request q : own) {
                if (chosen.contains(q)) {
                    Model.use(left.get(c), q.need, 1);
                    plan.served.add(q);
                    plan.shipments.add(new Shipment(c, q, q.need.clone()));
                } else unmet.add(q);
            }
        }

        // 2) اختيار أفضل مجموعة من الطلبات المتبقية
        unmet.sort(ResourceAllocation.BY_IMPORTANCE);
        List<Model.Request> selected = new ArrayList<>();
        if (unmet.size() <= EXACT_LIMIT) {
            select(unmet, 0, new ArrayList<>(), 0, Model.totalValue(unmet), selected,
                    new long[]{0}, home, left, helpers);
        } else {                                        // Greedy للأعداد الكبيرة
            for (Model.Request q : unmet) {
                selected.add(q);
                if (!feasible(selected, home, left, helpers)) selected.remove(selected.size() - 1);
            }
        }

        // 3) السحب من المركز الأصلي ثم من أقرب المراكز المساعدة
        for (Model.Request q : unmet) {
            if (!selected.contains(q)) { plan.unserved.add(q); continue; }
            List<Model.Center> sources = new ArrayList<>(helpers);
            sources.sort(Comparator.comparingDouble(c -> c.location.distance(q.area)));
            sources.add(0, home.get(q));
            int[] missing = q.need.clone();
            for (Model.Center c : sources) {
                int[] send = new int[Model.R];
                int total = 0;
                for (int r = 0; r < Model.R; r++) {
                    send[r] = Math.min(missing[r], left.get(c)[r]);
                    missing[r] -= send[r];
                    total += send[r];
                }
                if (total > 0) {
                    Model.use(left.get(c), send, 1);
                    plan.shipments.add(new Shipment(c, q, send));
                }
            }
            boolean completed = true;
            for (int amount : missing) if (amount > 0) { completed = false; break; }
            if (completed) plan.served.add(q);
            else plan.unserved.add(q); // حماية إضافية إذا لم تكفِ الموارد فعلياً
        }
        return plan;
    }

    /** هل يمكن تلبية كل الطلبات المختارة معاً؟ */
    private static boolean feasible(List<Model.Request> set, Map<Model.Request, Model.Center> home,
                                    Map<Model.Center, int[]> left, List<Model.Center> helpers) {
        for (int r = 0; r < Model.R; r++) {
            Map<Model.Center, Long> demand = new HashMap<>();
            for (Model.Request q : set) demand.merge(home.get(q), (long) q.need[r], Long::sum);
            long fromHelpers = 0, available = 0;
            for (Map.Entry<Model.Center, Long> e : demand.entrySet())
                fromHelpers += Math.max(0L, e.getValue() - left.get(e.getKey())[r]);
            for (Model.Center h : helpers) available += left.get(h)[r];
            if (fromHelpers > available) return false;
        }
        return true;
    }

    /** Backtracking مع حد أعلى: لا نكمل فرعاً لا يستطيع تجاوز أفضل قيمة حالية. */
    private static void select(List<Model.Request> unmet, int i, List<Model.Request> cur,
                               long value, long remaining, List<Model.Request> best, long[] bestValue,
                               Map<Model.Request, Model.Center> home,
                               Map<Model.Center, int[]> left, List<Model.Center> helpers) {
        if (value > bestValue[0]) {
            bestValue[0] = value;
            best.clear();
            best.addAll(cur);
        }
        if (i == unmet.size() || value + remaining <= bestValue[0]) return;

        Model.Request q = unmet.get(i);
        long nextRemaining = remaining - q.value();
        cur.add(q);
        if (feasible(cur, home, left, helpers))
            select(unmet, i + 1, cur, value + q.value(), nextRemaining,
                    best, bestValue, home, left, helpers);
        cur.remove(cur.size() - 1);
        select(unmet, i + 1, cur, value, nextRemaining, best, bestValue, home, left, helpers);
    }
}

// ==================== TextCorrector ====================

/**
 * المسألة الثانية: تقطيع نص بلا مسافات فيه أحرف مجهولة (?).
 * القاموس مصنف حسب طول الكلمة، ومرتب تنازلياً حسب الثقة.
 * n = طول النص ، W = عدد كلمات القاموس ، L = أطول كلمة.
 */
class TextCorrector {

    public static class Word {
        final String text; final int score;
        Word(String text, int score) { this.text = text; this.score = score; }
    }

    private final Map<Integer, List<Word>> byLength = new HashMap<>();
    private int maxLength = 0;

    /** إضافة كلمة مع درجة الثقة المأخوذة من القاموس. */
    public void add(String word, int score) {
        if (word == null) throw new IllegalArgumentException("word cannot be null");
        if (score < 0) throw new IllegalArgumentException("confidence score cannot be negative");
        if (word.isEmpty()) return;
        String w = word.toUpperCase(Locale.ROOT);
        List<Word> list = byLength.computeIfAbsent(w.length(), k -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).text.equals(w)) {
                if (score > list.get(i).score) list.set(i, new Word(w, score));
                list.sort((a, b) -> Integer.compare(b.score, a.score));
                return;
            }
        }
        list.add(new Word(w, score));
        list.sort((a, b) -> Integer.compare(b.score, a.score));
        maxLength = Math.max(maxLength, w.length());
    }

    private static boolean matches(String text, int pos, String word) {
        for (int i = 0; i < word.length(); i++) {
            char c = text.charAt(pos + i);
            if (c != '?' && c != word.charAt(i)) return false;
        }
        return true;
    }

    /** الكلمات المطابقة ابتداءً من pos: الأطول أولاً ثم الأعلى ثقة. */
    private List<Word> candidates(String text, int pos) {
        List<Word> result = new ArrayList<>();
        for (int len = Math.min(maxLength, text.length() - pos); len >= 1; len--)
            for (Word w : byLength.getOrDefault(len, Collections.emptyList()))
                if (matches(text, pos, w.text)) result.add(w);
        return result;
    }

    // ---------------- التصحيح التلقائي: أطول كلمة + تراجع ----------------
    // مع تذكر المواقع المسدودة: O(n * W * L)
    public List<String> autoCorrect(String text) {
        if (text == null) throw new IllegalArgumentException("text cannot be null");
        text = text.toUpperCase(Locale.ROOT);
        LinkedList<String> words = new LinkedList<>();
        return solve(text, 0, new boolean[text.length() + 1], words) ? words : null;
    }

    private boolean solve(String text, int pos, boolean[] dead, LinkedList<String> words) {
        if (pos == text.length()) return true;
        if (dead[pos]) return false;
        for (Word w : candidates(text, pos)) {
            words.addLast(w.text);
            if (solve(text, pos + w.text.length(), dead, words)) return true;
            words.removeLast();                 // تراجع
        }
        dead[pos] = true;
        return false;
    }

    // ---------------- حل تقريبي إذا لم يوجد تقطيع كامل ----------------
    // DP: أقل عدد من الأحرف المتروكة، وعند التساوي أعلى ثقة. O(n * W * L)
    public List<String> approximate(String text) {
        if (text == null) throw new IllegalArgumentException("text cannot be null");
        text = text.toUpperCase(Locale.ROOT);
        int n = text.length();
        int[] skipped = new int[n + 1];
        long[] score = new long[n + 1];
        String[] choice = new String[n];        // null = حرف متروك
        for (int i = n - 1; i >= 0; i--) {
            skipped[i] = skipped[i + 1] + 1;
            score[i] = score[i + 1];
            for (Word w : candidates(text, i)) {
                int j = i + w.text.length();
                long s = score[j] + w.score;
                if (skipped[j] < skipped[i] || (skipped[j] == skipped[i]
                        && (s > score[i] || (s == score[i] && choice[i] == null)))) {
                    skipped[i] = skipped[j];
                    score[i] = s;
                    choice[i] = w.text;
                }
            }
        }
        List<String> result = new ArrayList<>();
        for (int i = 0; i < n; ) {
            if (choice[i] == null) { result.add("[" + text.charAt(i) + "]"); i++; }
            else { result.add(choice[i]); i += choice[i].length(); }
        }
        return result;
    }

    // ---------------- توليد الحلول المحتملة ----------------
    public static class Solution {
        final List<String> words; final long score;
        Solution(List<String> words, long score) { this.words = words; this.score = score; }
        public String toString() { return String.join(" ", words) + "  (score=" + score + ")"; }
    }

    /**
     * يولد كل التقطيعات ثم يعيد أفضل limit منها.
     * أسوأ حالة أسية لأن عدد الحلول نفسه قد يكون أسياً.
     */
    public List<Solution> generate(String text, int limit) {
        if (text == null) throw new IllegalArgumentException("text cannot be null");
        if (limit < 0) throw new IllegalArgumentException("limit cannot be negative");
        if (limit == 0) return new ArrayList<>();
        text = text.toUpperCase(Locale.ROOT);
        List<Solution> out = new ArrayList<>();
        all(text, 0, new boolean[text.length() + 1], new LinkedList<>(), 0, out, limit);
        out.sort((a, b) -> Long.compare(b.score, a.score));
        return out;
    }

    private boolean all(String text, int pos, boolean[] dead, LinkedList<String> words,
                        long score, List<Solution> out, int limit) {
        if (pos == text.length()) {
            out.add(new Solution(new ArrayList<>(words), score));
            out.sort((a, b) -> Long.compare(b.score, a.score));
            if (out.size() > limit) out.remove(out.size() - 1);
            return true;
        }
        if (dead[pos]) return false;
        boolean found = false;
        for (Word w : candidates(text, pos)) {
            words.addLast(w.text);
            found |= all(text, pos + w.text.length(), dead, words, score + w.score, out, limit);
            words.removeLast();
        }
        if (!found) dead[pos] = true;
        return found;
    }

    /** المستخدم يختار كلمة كلمة، ولا تعرض إلا الخيارات التي تقود إلى حل كامل. */
    public List<String> interactive(String text, Scanner in) {
        if (text == null || in == null) throw new IllegalArgumentException("text/scanner cannot be null");
        text = text.toUpperCase(Locale.ROOT);
        boolean[] dead = new boolean[text.length() + 1];
        List<String> chosen = new ArrayList<>();
        int pos = 0;
        while (pos < text.length()) {
            List<String> options = new ArrayList<>();
            for (Word w : candidates(text, pos))
                if (solve(text, pos + w.text.length(), dead, new LinkedList<>())) options.add(w.text);
            if (options.isEmpty()) return null;
            System.out.println("Remaining: " + text.substring(pos));
            for (int i = 0; i < options.size(); i++)
                System.out.println("  " + (i + 1) + ") " + options.get(i));
            int pick = 0;
            while (pick < 1 || pick > options.size()) {
                System.out.print("Choose number: ");
                if (!in.hasNextLine()) return null;
                try { pick = Integer.parseInt(in.nextLine().trim()); }
                catch (NumberFormatException e) { pick = 0; }
            }
            chosen.add(options.get(pick - 1));
            pos += options.get(pick - 1).length();
        }
        return chosen;
    }
}

// ==================== Benchmark ====================

/** قياس زمن التنفيذ لكل خوارزمية على أحجام دخل مختلفة (متوسط 5 مرات بالميلي ثانية). */
class Benchmark {
    private static final Random RND = new Random(1);

    public static void main(String[] args) {
        time(() -> run(8), false);   // تسخين JVM

        System.out.println("Placement (k=3): n, bruteForce, divideAndConquer, costBF, costDC");
        for (int n : new int[]{10, 20, 40, 80}) {
            List<Model.Area> a = areas(n);
            System.out.printf("%d, %.3f, %.3f, %.1f, %.1f%n", n,
                    time(() -> CenterPlacement.bruteForce(a, 3), true),
                    time(() -> CenterPlacement.divideAndConquer(a, 3), true),
                    CenterPlacement.cost(a, CenterPlacement.bruteForce(a, 3)),
                    CenterPlacement.cost(a, CenterPlacement.divideAndConquer(a, 3)));
        }

        System.out.println("\nRoute: n, exact, approximate");
        Model.Area start = new Model.Area(-1, 50, 50);
        for (int n : new int[]{5, 7, 9, 11}) {
            List<Model.Area> a = areas(n);
            System.out.printf("%d, %.3f, %.3f%n", n,
                    time(() -> RoutePlanner.exact(start, a), true),
                    time(() -> RoutePlanner.approximate(start, a), true));
        }

        System.out.println("\nAllocation: n, bruteForce, greedy, backtracking, dp");
        int[] cap = {10, 10, 10, 10};
        for (int n : new int[]{8, 12, 16, 20}) {
            List<Model.Request> q = requests(n);
            System.out.printf("%d, %.3f, %.3f, %.3f, %.3f%n", n,
                    time(() -> ResourceAllocation.bruteForce(q, cap), true),
                    time(() -> ResourceAllocation.greedy(q, cap), true),
                    time(() -> ResourceAllocation.backtracking(q, cap), true),
                    time(() -> ResourceAllocation.dynamicProgramming(q, cap), true));
        }

        System.out.println("\nCross-center: unmet requests, time");
        for (int n : new int[]{8, 12, 16, 20}) {
            List<Model.Area> a = areas(n + 1);
            Model.Center busy = new Model.Center(0, a.get(0), new int[]{0, 0, 0, 0});
            busy.served.addAll(a);
            Model.Center helper = new Model.Center(1, a.get(n), cap);
            List<Model.Request> q = new ArrayList<>();
            for (Model.Request r : requests(n))
                q.add(new Model.Request(a.get(q.size()), r.need, r.priority, r.beneficiaries));
            System.out.printf("%d, %.3f%n", n,
                    time(() -> CrossCenterSupport.solve(Arrays.asList(busy, helper), q), true));
        }

        System.out.println("\nText: length, autoCorrect, generate(top 5)");
        TextCorrector t = new TextCorrector();
        String[] benchmarkWords = {"A", "AB", "B", "ABA"};
        int[] benchmarkScores = {1, 2, 1, 3};
        for (int i = 0; i < benchmarkWords.length; i++) t.add(benchmarkWords[i], benchmarkScores[i]);
        for (int n : new int[]{6, 10, 14, 18}) {
            StringBuilder sample = new StringBuilder();
            while (sample.length() < n) sample.append("AB?");
            String s = sample.substring(0, n);
            System.out.printf("%d, %.3f, %.3f%n", n,
                    time(() -> t.autoCorrect(s), true),
                    time(() -> t.generate(s, 5), true));
        }
    }

    private static void run(int n) {
        CenterPlacement.bruteForce(areas(n), 3);
        ResourceAllocation.dynamicProgramming(requests(n), new int[]{5, 5, 5, 5});
    }

    private static double time(Runnable r, boolean repeat) {
        int times = repeat ? 5 : 20;
        long t0 = System.nanoTime();
        for (int i = 0; i < times; i++) r.run();
        return (System.nanoTime() - t0) / 1e6 / times;
    }

    private static List<Model.Area> areas(int n) {
        List<Model.Area> list = new ArrayList<>();
        for (int i = 0; i < n; i++)
            list.add(new Model.Area(i, RND.nextDouble() * 100, RND.nextDouble() * 100));
        return list;
    }

    private static List<Model.Request> requests(int n) {
        List<Model.Request> list = new ArrayList<>();
        for (Model.Area a : areas(n)) {
            int[] need = new int[Model.R];
            for (int r = 0; r < Model.R; r++) need[r] = 1 + RND.nextInt(3);
            list.add(new Model.Request(a, need, 1 + RND.nextInt(5), 10 + RND.nextInt(200)));
        }
        return list;
    }
}
