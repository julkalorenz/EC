package main.java.app;

import java.util.List;
import java.util.Random;

import main.java.solver.*;

import main.java.models.Experiment;
import main.java.models.Solution;
import main.java.models.Node;
import main.java.utils.CSVParser;

/**
 * Main class will create new instances of solvers that inherit from GenericSolver
 * They will run the experiment and display the best solution found
 * Also display stats such as min, max and average time and score
 */
public class Main{
    public static void main(String[] args) {

        String[] datasets = {"TSPA", "TSPB"};
        float[] stoppingTimes = {15.9396f, 16.1847f};
        String[] recombinationOperators = {"operator1", "operator2"};
        boolean[] lsVariants = {true, false};

        for (String data : datasets) {

            float stoppingTime = data.equals("TSPA")
                    ? stoppingTimes[0]
                    : stoppingTimes[1];
            for (boolean useLS : lsVariants) {
                System.out.println(
                        "Running LNS on Dataset: " + data +
                                " | stopping time: " + stoppingTime +
                                " | LS after destroy-repair: " + useLS
                );

                CSVParser parser = new CSVParser("src/main/data/" + data + ".csv", ";");
                int[][] distanceMatrix = parser.getDistanceMatrix();
                int[][] objectiveMatrix = parser.getObjectiveMatrix();
                List<Node> nodes = parser.getNodes();
                int[] costs = nodes.stream().mapToInt(Node::getCost).toArray();

                GenericSolver solver = new LargeNeighborhoodSearchSolver(
                        distanceMatrix,
                        objectiveMatrix,
                        costs,
                        nodes,
                        stoppingTime,
                        0.3,
                        useLS
                );

                solver.setMethodName(
                        "LNS" + "_" + (useLS ? "WithLS" : "NoLS")
                );

                Experiment experiment = new Experiment(solver, data, 20);
                experiment.runExperiment();
                experiment.printStats();
            }

        }


//        for (String data : datasets) {
//
//            float stoppingTime = data.equals("TSPA")
//                    ? stoppingTimes[0]
//                    : stoppingTimes[1];
//            for (String op : recombinationOperators) {
//                boolean[] lsVariants;
//                if (op.equals("operator1")) {
//                    lsVariants = new boolean[]{true};            // only with LS
//                } else {
//                    lsVariants = new boolean[]{true, false};    // with & without LS
//                }
//                for (boolean useLS : lsVariants) {
//                    System.out.println(
//                            "Running HEA on Dataset: " + data +
//                                    " | stopping time: " + stoppingTime +
//                                    " | recombination: " + op +
//                                    " | LS after recombination: " + useLS
//                    );
//
//                    CSVParser parser = new CSVParser("src/main/data/" + data + ".csv", ";");
//                    int[][] distanceMatrix = parser.getDistanceMatrix();
//                    int[][] objectiveMatrix = parser.getObjectiveMatrix();
//                    List<Node> nodes = parser.getNodes();
//                    int[] costs = nodes.stream().mapToInt(Node::getCost).toArray();
//
//                    GenericSolver solver = new HybridEvolutionarySolver(
//                            distanceMatrix,
//                            objectiveMatrix,
//                            costs,
//                            nodes,
//                            stoppingTime,
//                            op,
//                            useLS
//                    );
//
//                    solver.setMethodName(
//                            "HEA_" + op + "_" + (useLS ? "WithLS" : "NoLS")
//                    );
//
//                    Experiment experiment = new Experiment(solver, data, 20);
//                    experiment.runExperiment();
//                    experiment.printStats();
//                }
//            }
//        }


//        String[] typeLS = {"Greedy", "Steepest"};
//        //String[] typeLS = {"Steepest"};
//        String[] neighborhoodLS = {"Node", "Edge"};
//        String[] initialSolutionLS = {"Greedy", "Random"};
//        String[] datasets = {"TSPA", "TSPB"};
//        for (String type : typeLS) {
//            for (String neighborhood : neighborhoodLS) {
//                for (String initialSolution : initialSolutionLS) {
//                    for (String dataset: datasets) {
//                        CSVParser parser = new CSVParser("src/main/data/" + dataset + ".csv", ";");
//                        int[][] distanceMatrix = parser.getDistanceMatrix();
//                        int[][] objectiveMatrix = parser.getObjectiveMatrix();
//                        List<Node> nodes = parser.getNodes();
//                        int[] costs = nodes.stream().mapToInt(Node::getCost).toArray();
//                        System.out.println("Running Local Search with Type: " + type + ", Neighborhood: " + neighborhood
//                                + ", Initial Solution: " + initialSolution + " on Dataset: " + dataset);
//                        GenericSolver solver = new LocalSearchSolver(
//                                distanceMatrix,
//                                objectiveMatrix,
//                                costs,
//                                nodes,
//                                type,
//                                neighborhood,
//                                initialSolution);
//                        Experiment experiment = new Experiment(solver, dataset);
//                        experiment.runExperiment();
//                        experiment.printStats();
//                        System.out.println("--------------------------------------------------");
//                    }
//                }
//            }
//        }
    }
}
