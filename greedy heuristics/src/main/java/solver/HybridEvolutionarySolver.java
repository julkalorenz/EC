package main.java.solver;

import main.java.models.Node;
import main.java.models.Solution;
import main.java.utils.CSVParser;

import java.util.*;

public class HybridEvolutionarySolver extends GenericSolver {

    // elite population - size 20, 20 best solutions, no copies/clones (compare scores)
    // steady state - offspring can be added to the population immediately after construction
    // parent selection - uniform probability
    // local search is applied to each offspring
    // runtime is the same as ILS/LNS solvers

    // recombination operators
        // operator 1 - locate in offspring common nodes and edges,
            // fill the rest with random chosen node (to obtain 50% of instace nodes),
            // common nodes and edges create subpaths, subpaths are connected randomly
        // operator 2 - choose one of the parents as starting solution,
            // remove all nodes not present in the other parent,
            // solution is repaired the same as LNS,
            // LS after recombination is optional for operator 2

    private float stoppingTimeSeconds;
    private String recombinationOperator; // "operator1" or "operator2"
    private boolean useLSAfterRecombination; // true or false, only for operator 2
    private int populationSize = 20;
    private PriorityQueue<Solution> population;
    private Map<Integer, Solution> scoreSet = new HashMap<>(); // to avoid duplicates
    private final Random rand = new Random();
    private NNAny2RegretWeightedSolver repairSolver;


    public HybridEvolutionarySolver(
            int[][] distanceMatrix,
            int[][] objectiveMatrix,
            int[] costs,
            List<Node> nodes,
            float stoppingTimeSeconds,
            String recombinationOperator,
            boolean useLSAfterRecombination
    ) {
        super(distanceMatrix, objectiveMatrix, costs, nodes, "Hybrid Evolutionary Solver");
        this.stoppingTimeSeconds = stoppingTimeSeconds;
        this.recombinationOperator = recombinationOperator;
        this.useLSAfterRecombination = useLSAfterRecombination;
        String name = "HEA_" + recombinationOperator;
        if (recombinationOperator.equals("operator2")) {
            name += useLSAfterRecombination ? "_LS" : "_noLS";
        }
        this.setMethodName(name);
        this.population = new PriorityQueue<>(Comparator.comparingInt(Solution::getScore));
        this.repairSolver = new NNAny2RegretWeightedSolver(
                distanceMatrix,
                objectiveMatrix,
                costs,
                nodes
        );
    }

    public Solution recombination2(Solution parent1, Solution parent2) {
        // remove all nodes from parent1 that are not in parent2
        Set<Integer> parent1NodeIDs = new HashSet<>();
        for (int nodeID : parent1.getPath()) {
            parent1NodeIDs.add(nodeID);
        }

        int[] parent2Path = parent2.getPath();
        int pathLength = parent2Path.length - 1;

        List<Integer> offspringPathList = new ArrayList<>();
        for (int nodeID : parent2Path) {
            if (parent1NodeIDs.contains(nodeID)) {
                offspringPathList.add(nodeID);
            }
        }

        int[] offspringPath = new int[offspringPathList.size() + 1];
        for (int i = 0; i < offspringPathList.size(); i++) {
            offspringPath[i] = offspringPathList.get(i);
        }
        offspringPath[offspringPathList.size()] = offspringPath[0];

        // repair the solution using NNAny2RegretWeightedSolver
        Solution offspring = repairSolver.completeSolution(offspringPath);

        return offspring;
    }

    @Override
    public Solution getSolution(int startNodeID) {

        GenericSolver initialSolver = new RandomSolver(
                this.getDistanceMatrix(),
                this.getObjectiveMatrix(),
                this.getCosts(),
                this.getNodes()
        );
        LocalSearchSolver localSearchSolver = new LocalSearchSolver(
                getDistanceMatrix(),
                getObjectiveMatrix(),
                getCosts(),
                getNodes(),
                "steepest",
                "edge",
                "random"
        );
        Set<Integer> allNodeIDs = new HashSet<>();
        for (Node node : getNodes()) {
            allNodeIDs.add(node.getId());
        }

        // step 1: generate initial population
        for (int i = 0; i < populationSize; i++) {
            Solution sol = initialSolver.getSolution(startNodeID);
            if (!scoreSet.containsKey(sol.getScore())) {
                population.add(sol);
                scoreSet.put(sol.getScore(), sol);
            }
        }

        // step 2: repeat until stopping time
        long startTime = System.nanoTime();
        int iters = 0;
        while (true) {
            long currentTime = System.nanoTime();
            float elapsedTimeSeconds = (currentTime - startTime) / 1_000_000_000.0f;
            if (elapsedTimeSeconds >= stoppingTimeSeconds) {
                break;
            }
            // step 3: select parents
            Solution[] populationList = population.toArray(new Solution[0]);
            Solution parent1 = populationList[rand.nextInt(populationSize)];
            Solution parent2;
            do {
                parent2 = populationList[rand.nextInt(populationSize)];
            } while (parent1 == parent2);

            // step 4: recombine
            Solution offspring;
            if (recombinationOperator.equals("operator1")) {
                offspring = null;
            } else {
                offspring = recombination2(parent1, parent2);
            }

            // step 5: local search (if applicable)
            if (useLSAfterRecombination) {
                // apply local search
                offspring = localSearchSolver.steepestLocalSearch(offspring, allNodeIDs);
            }

            // step 6: insert offspring to population
            int offspringScore = offspring.getScore();
            if (!scoreSet.containsKey(offspringScore)) {
                population.add(offspring);
                scoreSet.put(offspringScore, offspring);
                Solution worst = Collections.max(population, Comparator.comparingInt(Solution::getScore));
                population.remove(worst);
                scoreSet.remove(worst.getScore());
            }
            iters++;
        }

        // return best solution
        Solution bestSolution = population.peek();
        bestSolution.setMethodName(this.getMethodName());
        bestSolution.setIterationCount(iters);

        System.out.println("Final score map (score → solution hash):");
        for (Map.Entry<Integer, Solution> entry : scoreSet.entrySet()) {
            System.out.println(entry.getKey() + " → " + entry.getValue().hashCode());
        }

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
        GenericSolver heaSolver = new HybridEvolutionarySolver(
                distanceMatrix,
                objectiveMatrix,
                costs,
                nodes,
                stoppingA,
                "operator2",
                true
        );
        Solution solution = heaSolver.getSolution(0);
        System.out.println("Best solution score: " + solution.getScore());
        System.out.println("Best solution iters: " + solution.getIterationCount());
    }
}
