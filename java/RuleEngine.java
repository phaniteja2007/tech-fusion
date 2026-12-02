public class RuleEngine {

    public static String getIrrigationAdvice(String soil, double rainfall) {
        if (rainfall >= 20) return "No irrigation needed - sufficient rainfall.";
        if ("dry".equalsIgnoreCase(soil)) return "Irrigation required.";
        return "Irrigation can be monitored.";
    }

    public static String getFertilizerAdvice(String soil, String crop) {
        if ("rice".equalsIgnoreCase(crop)) {
            return "Consider nitrogen-rich fertilizer according to soil test.";
        }
        if ("groundnut".equalsIgnoreCase(crop)) {
            return "Consider balanced fertilizer according to soil test.";
        }
        return "Use fertilizer only based on soil-test recommendation.";
    }
}
