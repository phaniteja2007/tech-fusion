import java.util.*;

public class FieldGraph {
    private final Map<String, List<String>> graph = new HashMap<>();

    public void addConnection(String zone, String soil, String crop) {
        graph.computeIfAbsent(zone, k -> new ArrayList<>()).add(soil);
        graph.computeIfAbsent(soil, k -> new ArrayList<>()).add(crop);
    }

    public void bfs(String start) {
        if (!graph.containsKey(start)) return;
        Queue<String> q = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        q.add(start);
        visited.add(start);

        while (!q.isEmpty()) {
            String node = q.poll();
            System.out.print(node + " -> ");
            for (String next : graph.getOrDefault(node, List.of())) {
                if (visited.add(next)) q.add(next);
            }
        }
        System.out.println("END");
    }

    public void showGraph() {
        graph.forEach((k,v) -> System.out.println(k + " -> " + v));
    }
}
