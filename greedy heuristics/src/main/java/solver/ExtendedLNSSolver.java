package main.java.solver;

import main.java.models.Node;
import main.java.models.Solution;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ExtendedLNSSolver extends GenericSolver{

    private float stoppingTimeSeconds;
    private double REMOVE_FRACTION = 0.3;
    private boolean USE_LOCAL_SEARCH_AFTER_REPAIR = true;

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

    private class Segment {
        int startIndex;
        int cost;

        public Segment(int startIndex, int cost) {
            this.startIndex = startIndex;
            this.cost = cost;
        }
    }

    public int[] destroy1(Solution solution) {
        // previous destory, removes 5-node segments, rulette wheel selection based on cost

        int[] fullPath = solution.getPath();
        int pathLength = fullPath.length - 1;
        int nodesToRemoveCount = (int) (REMOVE_FRACTION * pathLength);
        int segmentLength = 7;
        int segmentsNeeded = nodesToRemoveCount / segmentLength;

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

        availableSegments.sort((a, b) -> Integer.compare(b.cost, a.cost)); // sort descending by cost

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


    @Override
    public Solution getSolution(int startNodeID) {
        // Step 1 - get random solution
        RandomSolver initialSolver = new RandomSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes()
        );
        Solution initialSolution = initialSolver.getSolution(startNodeID);

        // Step 2 - local search on initial solution
        LocalSearchSolver localSearchSolver = new LocalSearchSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes(),
                "Steepest",
                "Edge",
                "Random"
        );
        Set<Integer> allNodeIDs = new HashSet<>();
        for (Node node : getNodes()) {
            allNodeIDs.add(node.getId());
        }
        Solution currentSolution = localSearchSolver.steepestLocalSearch(initialSolution, allNodeIDs);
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
            // destroy
            int[] partialPath = destroy1(currentSolution);
            // repair
            Solution repairedSolution = repair1(partialPath);
            // optional local search
            if (USE_LOCAL_SEARCH_AFTER_REPAIR) {
                repairedSolution = localSearchSolver.steepestLocalSearch(repairedSolution, allNodeIDs);
            }
            // update best
            if (repairedSolution.getScore() < bestScore) {
                bestSolution = repairedSolution;
                bestScore = bestSolution.getScore();
                currentSolution = repairedSolution;
            }
            iters++;
            bestSolution.setIterationCount(iters);
        }
        bestSolution.setMethodName(this.getMethodName());
        return bestSolution;
    }

}
