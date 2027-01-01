import de.regelsuche.math.algorithms.dynamics.FeedbackSearch;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Limits;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Step;

/** One hour. The normalized target is the next thermal or electrical store level. */
record Plant(Area area, double capacity, double power, double conductance, double exportLimit) {
    enum Area { HEAT, PV }
    static final double ETA = .95;
    static final double WEAR = .01;
    static final double BUY = .32;
    static final double SELL = .08;

    static Plant of(Area area, int unit) {
        if (unit < 1 || unit > 3) throw new IllegalArgumentException("Unit");
        if (area == Area.PV) return new Plant(area, 5 * unit, unit == 1 ? 2.5 : 5, 0, unit + 2);
        // Thermal capacity over the entire 2 K band, in kWh.
        return new Plant(area, 8 * unit, 2 + 3 * unit, switch (unit) {
            case 1 -> .12;
            case 2 -> .20;
            default -> .26;
        }, 0);
    }

    record Observation(double outdoor, double load, double pv) {}

    double terminalSlope() {
        return -capacity * (area == Area.PV ? .16 : .30 / 3.5);
    }

    Hour hour(int utc, Observation weather) {
        if (area == Area.PV) return solar(weather.pv - weather.load);
        double loss = conductance * Math.max(0, 20 - weather.outdoor);
        double cop = Math.clamp(2.7 + .065 * weather.outdoor, 1.8, 4.6);
        double rate = utc < 6 ? .18 : utc >= 17 && utc < 21 ? .46 : .30;
        var stage = new ExactMpc.Stage(1 - 2 * conductance / capacity,
                -loss / capacity, (power - loss) / capacity,
                new double[0], new double[]{capacity * rate / cop});
        return new Hour(stage, loss, cop, rate);
    }

    private Hour solar(double surplus) {
        double low = Math.max(-power, Math.min(0, surplus)) / (ETA * capacity);
        double high = Math.min(power, Math.max(0, surplus)) * ETA / capacity;
        double kink = Math.max(0, surplus - exportLimit) * ETA / capacity;
        double free = WEAR * capacity;
        double paid = (WEAR + SELL / ETA) * capacity;
        double discharge = (BUY * ETA - WEAR) * capacity;
        boolean split = kink > 0 && kink < high;
        double slope = low < 0 ? discharge : kink > 0 ? free : paid;
        var stage = new ExactMpc.Stage(1, low, high, split ? new double[]{kink} : new double[0],
                split ? new double[]{free, paid} : new double[]{slope});
        return new Hour(stage, surplus, 1, BUY);
    }

    record Flow(double grid, double export, double spill, double throughput, double bill) {}

    final class Hour {
        final ExactMpc.Stage stage;
        final double balance;
        final double cop;
        final double tariff;

        Hour(ExactMpc.Stage stage, double balance, double cop, double tariff) {
            this.stage = stage;
            this.balance = balance;
            this.cop = cop;
            this.tariff = tariff;
        }

        Limits limits(double x) {
            double held = stage.retention() * x;
            return new Limits(Math.max(0, held + stage.minDelta()), Math.min(1, held + stage.maxDelta()));
        }

        double delta(double x, double next) {
            return capacity * (next - stage.retention() * x);
        }

        Flow flow(double x, double next) {
            double change = delta(x, next);
            if (area == Area.HEAT) {
                double grid = Math.max(0, change + balance) / cop;
                return new Flow(grid, 0, 0, 0, grid * tariff);
            }
            double net = balance - (change > 0 ? change / ETA : change * ETA);
            double grid = Math.max(0, -net);
            double export = Math.clamp(net, 0, exportLimit);
            return new Flow(grid, export, Math.max(0, net - exportLimit), Math.abs(change),
                    grid * BUY - export * SELL);
        }

        double expense(double x, double next) {
            Flow flow = flow(x, next);
            return flow.bill + WEAR * flow.throughput;
        }

        /** Express a plan as a fraction of attainable travel. PV direction is local.
         * On a reversal or empty projected interval fall back to self-consumption. */
        double execute(double x, double target, Hour actual) {
            Limits before = limits(x);
            Limits now = actual.limits(x);
            if (area == Area.HEAT) {
                double requested = delta(x, target) + balance;
                double produced = actual.stage.retention() * x + (requested - actual.balance) / capacity;
                return Math.clamp(produced, now.low(), now.high());
            }
            if (before.low() == before.high() || balance * actual.balance <= 0) return actual.basic(x);
            double fraction = (target - before.low()) / (before.high() - before.low());
            return Math.clamp(now.low() + fraction * (now.high() - now.low()), now.low(), now.high());
        }

        double basic(double x) {
            return area == Area.PV && balance > 0 ? limits(x).high() : limits(x).low();
        }
    }

    /** Issues forecasts exclusively from completed days. No realized hour is retained. */
    Forecast forecast(Observation[] data, int index, int history) {
        if (history < 1 || index < 24 * history || index > data.length) {
            throw new IllegalArgumentException("Insufficient history");
        }
        Hour[] hours = new Hour[24];
        for (int t = 0; t < hours.length; t++) {
            double temperature = 0, load = 0, pv = 0;
            for (int d = 1; d <= history; d++) {
                Observation past = data[index + t - 24 * d];
                temperature += past.outdoor;
                load += past.load;
                pv += past.pv;
            }
            hours[t] = hour((index + t) % 24, new Observation(temperature / history, load / history, pv / history));
        }
        return new Forecast(hours);
    }

    final class Forecast implements FeedbackSearch.Model<Double> {
        final Hour[] hours;
        final double[] smart = new double[24];
        final double[] margin = new double[24];
        int calls;

        Forecast(Hour[] hours) {
            this.hours = hours;
            for (int t = 0; t < hours.length; t++) {
                if (area == Area.HEAT) heatFeatures(t);
                else solarFeatures(t);
            }
        }

        private void heatFeatures(int t) {
            double price = hours[t].tariff / hours[t].cop;
            double premium = 0, need = 0, retained = 1;
            for (int j = t + 1; j < Math.min(t + 9, hours.length); j++) {
                retained *= hours[j].stage.retention();
                double extra = hours[j].tariff / hours[j].cop * retained - price;
                premium = Math.max(premium, extra);
                if (extra > .005) need += hours[j].balance / retained;
            }
            smart[t] = Math.min(1, need / capacity);
            margin[t] = Math.min(1, premium / .08);
        }

        private void solarFeatures(int t) {
            double reserve = 0;
            for (int j = t + 1; j < hours.length; j++) {
                reserve += Math.clamp(hours[j].balance - exportLimit, 0, power) * ETA;
            }
            smart[t] = hours[t].balance <= 0 ? 0 : Math.max(0, 1 - reserve / capacity);
            margin[t] = Math.clamp((hours[t].balance - exportLimit) / power, -1, 1);
        }

        @Override public int features() { return 4; }
        @Override public double feature(Double x, int t, int index) {
            return switch (index) {
                case 0 -> hours[t].basic(x);
                case 1 -> smart[t];
                case 2 -> margin[t];
                case 3 -> x;
                default -> throw new IllegalArgumentException("Unknown feature");
            };
        }
        @Override public Limits limits(Double x, int t) { return hours[t].limits(x); }
        @Override public Step<Double> advance(Double x, int t, double action) {
            calls++;
            return new Step<>(action, hours[t].expense(x, action));
        }
        @Override public double terminal(Double x) { return x * terminalSlope(); }

        double exact(double x, boolean highOnTies) {
            var stages = new ExactMpc.Stage[24];
            for (int i = 0; i < stages.length; i++) stages[i] = hours[i].stage;
            return ExactMpc.next(x, stages, terminalSlope(), highOnTies);
        }
    }
}
