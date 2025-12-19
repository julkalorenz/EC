package main.java.solver;

import main.java.models.Node;
import main.java.models.Solution;
import main.java.utils.CSVParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ExtendedLNSSolver extends GenericSolver{

    private float stoppingTimeSeconds;
    private double REMOVE_FRACTION = 0.3;
    private boolean USE_LOCAL_SEARCH_AFTER_REPAIR = true;

    private double[] destroyWieghts = {1.0, 1.0, 1.0};
    private double[] repairWeights = {1.0, 1.0};
    private int[] destroyUsageCounts = {0, 0, 0};
    private int[] repairUsageCounts = {0, 0};
    private static final double ALPHA = 0.2;
    private static final double MIN_WEIGHT = 0.05;

    public ExtendedLNSSolver(
            int[][] distanceMatrix,
            int[][] objectiveMatrix,
            int[] costs,
            List<Node> nodes,
            float stoppingTimeSeconds,
            double removeFraction,
            boolean useLocalSearchAfterRepair
    ) {
        super(distanceMatrix, objectiveMatrix, costs, nodes, "Extended_LNS");
        this.stoppingTimeSeconds = stoppingTimeSeconds;
        this.REMOVE_FRACTION = removeFraction;
        this.USE_LOCAL_SEARCH_AFTER_REPAIR = useLocalSearchAfterRepair;
    }

    public void resetState() {
        this.destroyWieghts = new double[]{1.0, 1.0, 1.0};
        this.repairWeights = new double[]{1.0, 1.0};
        this.destroyUsageCounts = new int[]{0, 0, 0};
        this.repairUsageCounts = new int[]{0, 0};
    }

    private class Segment {
        int startIndex;
        int cost;

        public Segment(int startIndex, int cost) {
            this.startIndex = startIndex;
            this.cost = cost;
        }
    }

    public List<Segment> getAvailableSegments(int[] fullPath, int segmentLength) {
        int pathLength = fullPath.length - 1;
        List<Segment> availableSegments = new ArrayList<>();

        for (int i = 0; i < pathLength; i++) {
            int cost = 0;
            for (int k = 0; k < segmentLength; k++) {
                int idx = (i + k) % pathLength;
                int nextIdx = (i + k + 1) % pathLength;
                cost += getCosts()[fullPath[idx]] + getDistanceMatrix()[fullPath[idx]][fullPath[nextIdx]];
            }
            availableSegments.add(new Segment(i, cost));
        }
        return availableSegments;
    }

    public int[] destroy1(Solution solution) {
        // previous destory, removes 5-node segments, rulette wheel selection based on cost
        int[] fullPath = solution.getPath();
        int pathLength = fullPath.length - 1;
        int nodesToRemoveCount = (int) (REMOVE_FRACTION * pathLength);
        int segmentLength = 5;
        int segmentsNeeded = nodesToRemoveCount / segmentLength;

        List<Segment> availableSegments = getAvailableSegments(fullPath, segmentLength);

        boolean[] removedNodes = new boolean[pathLength];
        int segmentsRemoved = 0;

        while (segmentsRemoved < segmentsNeeded && !availableSegments.isEmpty()) {

            int totalCost = 0;
            List<Segment> validSegments = new ArrayList<>();

            for (Segment seg : availableSegments) {
                boolean overlaps = false;
                for (int k = 0; k < segmentLength; k++) {
                    int idx = (seg.startIndex + k) % pathLength;
                    if (removedNodes[idx]) {
                        overlaps = true;
                        break;
                    }
                }
                if (!overlaps) {
                    validSegments.add(seg);
                    totalCost += seg.cost;
                }
            }

            if (validSegments.isEmpty()) break;

            int spin = (int) (Math.random() * totalCost);
            int currentSum = 0;
            Segment selectedSegment = null;

            for (Segment seg : validSegments) {
                currentSum += seg.cost;
                if (currentSum >= spin) {
                    selectedSegment = seg;
                    break;
                }
            }

            if (selectedSegment == null) selectedSegment = validSegments.getLast();

            for (int k = 0; k < segmentLength; k++) {
                int idx = (selectedSegment.startIndex + k) % pathLength;
                removedNodes[idx] = true;
            }
            segmentsRemoved++;

            availableSegments.remove(selectedSegment);
        }

        int[] partialPath = new int[pathLength - (segmentsRemoved * segmentLength)];
        int currentIdx = 0;
        for (int i = 0; i < pathLength; i++) {
            if (!removedNodes[i]) {
                partialPath[currentIdx++] = fullPath[i];
            }
        }

        return partialPath;
    }

    public int[] destroy2(Solution solution) {
        // idea: remove just worst segments + randomize segment legnth
        int[] fullPath = solution.getPath();
        int pathLength = fullPath.length - 1;
        int nodesToRemoveCount = (int) (REMOVE_FRACTION * pathLength);
        int segmentLength = 3 + (int)(Math.random() * 5); // random length between 3 and 8

        List<Segment> availableSegments = getAvailableSegments(fullPath, segmentLength);
        availableSegments.sort((a, b) -> Integer.compare(b.cost, a.cost));

        boolean[] removedNodes = new boolean[pathLength];
        int removedCount = 0;

        for (Segment seg : availableSegments) {

            if (removedCount >= nodesToRemoveCount) break;

            boolean overlaps = false;
            for (int k = 0; k < segmentLength; k++) {
                int idx = (seg.startIndex + k) % pathLength;
                if (removedNodes[idx]) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) continue;

            for (int k = 0; k < segmentLength; k++) {
                int idx = (seg.startIndex + k) % pathLength;
                if (!removedNodes[idx]) {
                    removedNodes[idx] = true;
                    removedCount++;
                }
            }
        }

        int[] partialPath = new int[pathLength - removedCount];
        int currentIdx = 0;
        for (int i = 0; i < pathLength; i++) {
            if (!removedNodes[i]) {
                partialPath[currentIdx++] = fullPath[i];
            }
        }

        return partialPath;
    }

    public int[] destroy3(Solution solution) {
        // remove random segments of random length
        int[] fullPath = solution.getPath();
        int pathLength = fullPath.length - 1;
        int nodesToRemoveCount = (int) (REMOVE_FRACTION * pathLength);

        boolean[] removedNodes = new boolean[pathLength];
        int removedCount = 0;

        while (removedCount < nodesToRemoveCount) {
            int segmentLength = 3 + (int)(Math.random() * 5); // random length between 3 and 8
            int startIndex = (int)(Math.random() * pathLength);

            boolean overlaps = false;
            for (int k = 0; k < segmentLength; k++) {
                int idx = (startIndex + k) % pathLength;
                if (removedNodes[idx]) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) continue;

            for (int k = 0; k < segmentLength; k++) {
                int idx = (startIndex + k) % pathLength;
                if (!removedNodes[idx]) {
                    removedNodes[idx] = true;
                    removedCount++;
                    if (removedCount >= nodesToRemoveCount) break;
                }
            }
        }
        int[] partialPath = new int[pathLength - removedCount];
        int currentIdx = 0;
        for (int i = 0; i < pathLength; i++) {
            if (!removedNodes[i]) {
                partialPath[currentIdx++] = fullPath[i];
            }
        }
        return partialPath;
    }


    public Solution repair1(int[] partialPath) {
        // previous repair method, nn with any 2-regret weighted
        NNAny2RegretWeightedSolver repairSolver = new NNAny2RegretWeightedSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes()
        );
        return repairSolver.completeSolution(partialPath);
    }

    public Solution repair2(int[] partialPath) {
        // greedy insertion, greedy cycle solver
        GreedyCycleSolver repairSolver = new GreedyCycleSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes()
        );
        return repairSolver.completeSolution(partialPath);
    }

    private int selectOperator(double[] weights) {
        // roulette wheel selection for operator selection
        double sum = 0.0;
        for (double w : weights) sum += w;
        double rand = Math.random() * sum;
        double cumulative = 0.0;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (rand <= cumulative) return i;
        }
        return 0; // Fallback
    }


    @Override
    public Solution getSolution(int startNodeID) {
        // reset state - initialize weights and usage counts
        resetState();

        // Step 1 and Step 2 - initial solution (greedy) + local search on initial solution
        LocalSearchSolver localSearchSolver = new LocalSearchSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes(),
                "Steepest",
                "Edge",
                "Greedy"
        );
        Set<Integer> allNodeIDs = new HashSet<>();
        for (Node node : getNodes()) {
            allNodeIDs.add(node.getId());
        }

        Solution currentSolution = localSearchSolver.getSolution(startNodeID);

        Solution bestSolution = currentSolution;
        float bestScore = bestSolution.getScore();


        long startTime = System.nanoTime();
        int iters = 0;
        while (true) {
            long currentTime = System.nanoTime();
            float elapsedTimeSeconds = (currentTime - startTime) / 1_000_000_000.0f;
            if (elapsedTimeSeconds >= stoppingTimeSeconds) {
                break;
            }

            double currentScore = currentSolution.getScore();

            // select destroy and repair operator
            int destroyOpIndex = selectOperator(destroyWieghts);
            int repairOpIndex = selectOperator(repairWeights);
            destroyUsageCounts[destroyOpIndex]++;
            repairUsageCounts[repairOpIndex]++;

            int[] partialPath = switch (destroyOpIndex) {
                case 0 -> destroy1(currentSolution);
                case 1 -> destroy2(currentSolution);
                case 2 -> destroy3(currentSolution);
                default -> destroy1(currentSolution);
            };

            Solution repairedSolution = switch (repairOpIndex) {
                case 0 -> repair1(partialPath);
                case 1 -> repair2(partialPath);
                default -> repair1(partialPath);
            };

            // optional local search
            if (USE_LOCAL_SEARCH_AFTER_REPAIR) {
                repairedSolution = localSearchSolver.steepestLocalSearch(repairedSolution, allNodeIDs);
            }

            // acceptance criteria and update best
            int newScore = repairedSolution.getScore();

            boolean accepted = false;
            if (newScore < currentScore) {
                accepted = true;
                currentSolution = repairedSolution;
            } else {
                double acceptanceProb = Math.exp((currentScore - newScore) / 1000.0);
                if (Math.random() < acceptanceProb) {
                    accepted = true;
                    currentSolution = repairedSolution;
                }
            }

            boolean improved = false;
            if (accepted && newScore < bestScore) {
                improved = true;
                bestSolution = repairedSolution;
                bestScore = bestSolution.getScore();
            }
            // update weights + avoid weight collapse
            double reward;
            if (improved) {
                reward = 5.0;
            } else if (accepted && newScore < currentScore) {
                reward = 2.0;
            } else if (accepted) {
                reward = 1.0;
            } else {
                reward = 0.0;
            }
            destroyWieghts[destroyOpIndex] = Math.max(
                    MIN_WEIGHT,
                    (1 - ALPHA) * destroyWieghts[destroyOpIndex] + ALPHA * reward
            );
            repairWeights[repairOpIndex] = Math.max(
                    MIN_WEIGHT,
                    (1 - ALPHA) * repairWeights[repairOpIndex] + ALPHA * reward
            );

            iters++;
            bestSolution.setIterationCount(iters);
        }

        // print weights and usage counts
//        System.out.println("Destroy Operator Weights and Usage Counts:");
//        for (int i = 0; i < destroyWieghts.length; i++) {
//            System.out.printf("Destroy %d: Weight=%.4f, Usage=%d%n", i + 1, destroyWieghts[i], destroyUsageCounts[i]);
//        }
//        System.out.println("Repair Operator Weights and Usage Counts:");
//        for (int i = 0; i < repairWeights.length; i++) {
//            System.out.printf("Repair %d: Weight=%.4f, Usage=%d%n", i + 1, repairWeights[i], repairUsageCounts[i]);
//        }

        bestSolution.setMethodName(this.getMethodName());
        return bestSolution;
    }

    public static void main(String[] args) {
        String dataset = "TSPA";
        float stoppingA = 15.9396f;
        float stoppingB = 16.1847f;
        CSVParser parser = new CSVParser("src/main/data/" + dataset + ".csv", ";");
        int[][] distanceMatrix = parser.getDistanceMatrix();
        int[][] objectiveMatrix = parser.getObjectiveMatrix();
        List<Node> nodes = parser.getNodes();
        int[] costs = nodes.stream().mapToInt(Node::getCost).toArray();
        GenericSolver extendedLNS = new ExtendedLNSSolver(
                distanceMatrix,
                objectiveMatrix,
                costs,
                nodes,
                stoppingA,
                0.4,
                true
        );
        Solution solution = extendedLNS.getSolution(0);
        System.out.println("Adaptive Large Neighborhood Search solution score: " + solution.getScore());
        System.out.println("Adaptive Large Neighborhood Search solution iters: " + solution.getIterationCount());
    }

}
