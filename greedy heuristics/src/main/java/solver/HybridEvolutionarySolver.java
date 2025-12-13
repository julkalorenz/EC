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

    private void resetSolverState() {
        population.clear();
        scoreSet.clear();
    }


    public Solution recombination1(Solution parent1, Solution parent2) {
        int[] path1 = parent1.getPath();
        int[] path2 = parent2.getPath();
        int pathLength = path1.length - 1; // exclude duplicate start/end node
        
        // Step 1: Find common nodes (both parents visit these nodes)
        Set<Integer> nodes1 = new HashSet<>();
        Set<Integer> nodes2 = new HashSet<>();
        for (int i = 0; i < pathLength; i++) {
            nodes1.add(path1[i]);
            nodes2.add(path2[i]);
        }
        Set<Integer> commonNodes = new HashSet<>(nodes1);
        commonNodes.retainAll(nodes2);
        
        // Step 2: Find common edges (both parents use these edges)
        Set<String> edges1 = new HashSet<>();
        Set<String> edges2 = new HashSet<>();
        for (int i = 0; i < pathLength; i++) {
            edges1.add(path1[i] + "-" + path1[i + 1]);
            edges2.add(path2[i] + "-" + path2[i + 1]);
        }
        Set<String> commonEdges = new HashSet<>(edges1);
        commonEdges.retainAll(edges2);
        
        // Step 3: Build subpaths from common edges
        // Create adjacency map from common edges
        Map<Integer, Integer> nextNode = new HashMap<>();
        for (String edge : commonEdges) {
            String[] parts = edge.split("-");
            int from = Integer.parseInt(parts[0]);
            int to = Integer.parseInt(parts[1]);
            nextNode.put(from, to);
        }
        
        // Extract subpaths by following chains
        Set<Integer> visited = new HashSet<>();
        List<List<Integer>> subpaths = new ArrayList<>();
        
        for (int node : commonNodes) {
            if (!visited.contains(node)) {
                List<Integer> subpath = new ArrayList<>();
                int current = node;
                
                // Follow the chain forward as far as possible
                while (commonNodes.contains(current) && !visited.contains(current)) {
                    visited.add(current);
                    subpath.add(current);
                    if (nextNode.containsKey(current)) {
                        current = nextNode.get(current);
                    } else {
                        break;
                    }
                }
                
                subpaths.add(subpath);
            }
        }
        
        // Step 4: Add random nodes to reach target size
        Set<Integer> usedNodes = new HashSet<>(commonNodes);
        List<Integer> availableNodes = new ArrayList<>();
        for (int i = 0; i < getNodes().size(); i++) {
            if (!usedNodes.contains(i)) {
                availableNodes.add(i);
            }
        }
        
        int nodesToAdd = pathLength - commonNodes.size();
        Collections.shuffle(availableNodes, rand);
        for (int i = 0; i < nodesToAdd; i++) {
            List<Integer> singleNode = new ArrayList<>();
            singleNode.add(availableNodes.get(i));
            subpaths.add(singleNode);
        }
        
        // Step 5: Shuffle subpaths
        Collections.shuffle(subpaths, rand);
        
        // Step 6: Connect subpaths randomly (choosing random ends)
        List<Integer> finalPath = new ArrayList<>();
        
        for (int i = 0; i < subpaths.size(); i++) {
            List<Integer> subpath = subpaths.get(i);
            
            // Randomly decide whether to reverse this subpath
            if (rand.nextBoolean()) {
                Collections.reverse(subpath);
            }
            
            finalPath.addAll(subpath);
        }
        
        // Step 7: Create the path array (close the cycle)
        int[] offspringPath = new int[finalPath.size() + 1];
        for (int i = 0; i < finalPath.size(); i++) {
            offspringPath[i] = finalPath.get(i);
        }
        offspringPath[finalPath.size()] = offspringPath[0]; // close the cycle
        
        // Step 8: Create and return the solution
        return new Solution(
            getNodes(),
            getObjectiveMatrix(),
            getDistanceMatrix(),
            getCosts(),
            offspringPath,
            getMethodName()
        );
    }

    public Solution recombination2(Solution parent1, Solution parent2) {

        Set<Integer> parent1Nodes = new HashSet<>();
        for (int node : parent1.getPath()) {
            parent1Nodes.add(node);
        }

        List<Integer> partialPath = new ArrayList<>();
        Set<Integer> used = new HashSet<>();

        int[] p2 = parent2.getPath();
        for (int i = 0; i < p2.length - 1; i++) {
            int node = p2[i];
            if (parent1Nodes.contains(node) && used.add(node)) {
                partialPath.add(node);
            }
        }

        int[] offspringPath = new int[partialPath.size() + 1];
        for (int i = 0; i < partialPath.size(); i++) {
            offspringPath[i] = partialPath.get(i);
        }
        offspringPath[partialPath.size()] = offspringPath[0];

        return repairSolver.completeSolution(offspringPath);
    }


    @Override
    public Solution getSolution(int startNodeID) {

        // reset state
        resetSolverState();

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
                "Steepest",
                "Edge",
                "Random"
        );
        Set<Integer> allNodeIDs = new HashSet<>();
        for (Node node : getNodes()) {
            allNodeIDs.add(node.getId());
        }

        // step 1: generate initial population
        for (int i = 0; i < populationSize; i++) {
            Solution sol = initialSolver.getSolution(startNodeID);
            if (!scoreSet.containsKey(sol.getScore())) {
                sol = localSearchSolver.steepestLocalSearch(sol, allNodeIDs);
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
                offspring = recombination1(parent1, parent2);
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

//        System.out.println("Final score map (score → solution hash):");
//        for (Map.Entry<Integer, Solution> entry : scoreSet.entrySet()) {
//            System.out.println(entry.getKey() + " → " + entry.getValue().hashCode());
//        }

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
