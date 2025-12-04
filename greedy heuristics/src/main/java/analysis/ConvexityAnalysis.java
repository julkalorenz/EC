package main.java.analysis;

import main.java.models.Node;
import main.java.models.Solution;
import main.java.solver.GenericSolver;
import main.java.utils.ConvexityPlotDrawer;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

/**
 * Analyzes the Global Convexity (Fitness-Distance Correlation) of a TSP problem.
 * Generates local optima population, calculates similarity metrics, and produces
 * scatter plots with Pearson correlation coefficients.
 */
public class ConvexityAnalysis {

    private static final int BAR_WIDTH = 40;

    private GenericSolver greedySolver;      // For generating population of local optima
    private GenericSolver referenceSolver;   // For finding global best proxy
    private String datasetName;
    private int populationSize;

    private List<Solution> population;
    private Solution bestInPop;
    private Solution globalBest;

    // Pre-computed similarity data for efficiency
    private List<Set<Integer>> populationNodeSets;
    private List<Set<String>> populationEdgeSets;

    // Store correlation results for final summary
    private double corrBestPopNodes, corrBestPopEdges;
    private double corrGlobalNodes, corrGlobalEdges;
    private double corrAvgNodes, corrAvgEdges;

    public ConvexityAnalysis(GenericSolver greedySolver, GenericSolver referenceSolver, String datasetName) {
        this(greedySolver, referenceSolver, datasetName, 1000);
    }

    public ConvexityAnalysis(GenericSolver greedySolver, GenericSolver referenceSolver, 
                            String datasetName, int populationSize) {
        this.greedySolver = greedySolver;
        this.referenceSolver = referenceSolver;
        this.datasetName = datasetName;
        this.populationSize = populationSize;
    }

    /**
     * Main analysis method that orchestrates the entire convexity analysis.
     */
    public void run() {
        System.out.println("\n=== Convexity Analysis: " + datasetName + " ===");
        
        // Step 1: Generate population of local optima
        System.out.println("Generating population (" + populationSize + " local optima):");
        generatePopulation();
        
        // Step 2: Find reference solutions (quick, no progress bar needed)
        findReferenceSolutions();
        
        // Step 3: Pre-compute node and edge sets for efficiency (quick)
        precomputeSimilarityData();
        
        // Step 4: Run all analysis scenarios and generate plots
        System.out.println("Calculating similarities & generating plots:");
        runAllScenarios();
        
        // Final summary
        printFinalSummary();
    }

    /**
     * Prints progress bar to console.
     */
    private void printProgressBar(int current, int total) {
        double progress = (current + 1) / (double) total;
        int filled = (int) (BAR_WIDTH * progress);
        int percent = (int) (progress * 100);
        String bar = "█".repeat(filled) + "-".repeat(BAR_WIDTH - filled);
        System.out.print("\rProgress: [" + bar + "] " + percent + "%");
        System.out.flush();
    }

    /**
     * Generates population of local optima by running greedySolver multiple times.
     */
    private void generatePopulation() {
        population = new ArrayList<>(populationSize);
        
        for (int i = 0; i < populationSize; i++) {
            // startNodeId doesn't matter since greedySolver uses random start
            Solution sol = greedySolver.getSolution(0);
            population.add(sol);
            printProgressBar(i, populationSize);
        }
        System.out.println(" Done!");
    }

    /**
     * Finds the best solution in population and generates a global best proxy.
     */
    private void findReferenceSolutions() {
        // Find best in population
        bestInPop = population.stream()
                .min(Comparator.comparingInt(Solution::getScore))
                .orElseThrow(() -> new IllegalStateException("Population is empty"));
        
        // Generate global best using reference solver
        globalBest = referenceSolver.getSolution(0);
    }

    /**
     * Pre-computes node sets and edge sets for all solutions for O(N^2) efficiency.
     */
    private void precomputeSimilarityData() {
        populationNodeSets = new ArrayList<>(populationSize);
        populationEdgeSets = new ArrayList<>(populationSize);
        
        for (Solution sol : population) {
            populationNodeSets.add(sol.getSelectedNodeIds());
            populationEdgeSets.add(sol.getNormalizedEdges());
        }
    }

    /**
     * Runs all 6 analysis scenarios (3 scenarios x 2 metrics).
     */
    private void runAllScenarios() {
        String outputDir = "results/convexity/" + datasetName + "/";
        
        // Ensure output directory exists
        new File(outputDir).mkdirs();

        // Arrays to store results for CSV output
        List<String[]> csvResults = new ArrayList<>();
        csvResults.add(new String[]{"Dataset", "Scenario", "Metric", "Correlation"});

        int totalSteps = 6; // 6 scenarios total
        int currentStep = 0;

        // Scenario 1: Similarity to Best in Population - Nodes
        Set<Integer> bestInPopNodes = bestInPop.getSelectedNodeIds();
        Set<String> bestInPopEdges = bestInPop.getNormalizedEdges();
        
        AnalysisResult resultBestPopNodes = analyzeSimilarityToReference(bestInPopNodes, "Nodes", bestInPop);
        generateAndSavePlot(resultBestPopNodes, "BestInPop_Nodes", outputDir);
        corrBestPopNodes = resultBestPopNodes.correlation;
        csvResults.add(new String[]{datasetName, "BestInPop", "Nodes", String.format("%.4f", corrBestPopNodes)});
        printProgressBar(currentStep++, totalSteps);
        
        // Scenario 2: Similarity to Best in Population - Edges
        AnalysisResult resultBestPopEdges = analyzeSimilarityToReference(bestInPopEdges, "Edges", bestInPop);
        generateAndSavePlot(resultBestPopEdges, "BestInPop_Edges", outputDir);
        corrBestPopEdges = resultBestPopEdges.correlation;
        csvResults.add(new String[]{datasetName, "BestInPop", "Edges", String.format("%.4f", corrBestPopEdges)});
        printProgressBar(currentStep++, totalSteps);

        // Scenario 3: Similarity to Global Best - Nodes
        Set<Integer> globalBestNodes = globalBest.getSelectedNodeIds();
        Set<String> globalBestEdges = globalBest.getNormalizedEdges();
        
        AnalysisResult resultGlobalNodes = analyzeSimilarityToReference(globalBestNodes, "Nodes", null);
        generateAndSavePlot(resultGlobalNodes, "GlobalBest_Nodes", outputDir);
        corrGlobalNodes = resultGlobalNodes.correlation;
        csvResults.add(new String[]{datasetName, "GlobalBest", "Nodes", String.format("%.4f", corrGlobalNodes)});
        printProgressBar(currentStep++, totalSteps);
        
        // Scenario 4: Similarity to Global Best - Edges
        AnalysisResult resultGlobalEdges = analyzeSimilarityToReference(globalBestEdges, "Edges", null);
        generateAndSavePlot(resultGlobalEdges, "GlobalBest_Edges", outputDir);
        corrGlobalEdges = resultGlobalEdges.correlation;
        csvResults.add(new String[]{datasetName, "GlobalBest", "Edges", String.format("%.4f", corrGlobalEdges)});
        printProgressBar(currentStep++, totalSteps);

        // Scenario 5: Average Similarity - Nodes
        AnalysisResult resultAvgNodes = analyzeAverageSimilarity("Nodes");
        generateAndSavePlot(resultAvgNodes, "AvgSimilarity_Nodes", outputDir);
        corrAvgNodes = resultAvgNodes.correlation;
        csvResults.add(new String[]{datasetName, "Average", "Nodes", String.format("%.4f", corrAvgNodes)});
        printProgressBar(currentStep++, totalSteps);
        
        // Scenario 6: Average Similarity - Edges
        AnalysisResult resultAvgEdges = analyzeAverageSimilarity("Edges");
        generateAndSavePlot(resultAvgEdges, "AvgSimilarity_Edges", outputDir);
        corrAvgEdges = resultAvgEdges.correlation;
        csvResults.add(new String[]{datasetName, "Average", "Edges", String.format("%.4f", corrAvgEdges)});
        printProgressBar(currentStep++, totalSteps);

        System.out.println(" Done!");

        // Save CSV summary
        saveCSVSummary(csvResults, outputDir + "correlation_summary.csv");
    }

    /**
     * Prints the final summary of correlation results.
     */
    private void printFinalSummary() {
        System.out.println("\nResults saved to: results/convexity/" + datasetName + "/");
        System.out.println("Correlation Summary:");
        System.out.println("  BestInPop  -> Nodes: " + String.format("%.4f", corrBestPopNodes) + 
                          " | Edges: " + String.format("%.4f", corrBestPopEdges));
        System.out.println("  GlobalBest -> Nodes: " + String.format("%.4f", corrGlobalNodes) + 
                          " | Edges: " + String.format("%.4f", corrGlobalEdges));
        System.out.println("  Average    -> Nodes: " + String.format("%.4f", corrAvgNodes) + 
                          " | Edges: " + String.format("%.4f", corrAvgEdges));
        System.out.println("Best in population score: " + bestInPop.getScore());
        System.out.println("Global best score: " + globalBest.getScore());
    }

    /**
     * Analyzes similarity to a reference solution (for Scenarios 1 and 2).
     * @param referenceSet The node or edge set of the reference solution
     * @param metricType "Nodes" or "Edges"
     * @param excludeSolution Solution to exclude (null if reference is external)
     */
    private AnalysisResult analyzeSimilarityToReference(Set<?> referenceSet, String metricType, 
                                                        Solution excludeSolution) {
        List<Double> objectives = new ArrayList<>();
        List<Double> similarities = new ArrayList<>();
        
        for (int i = 0; i < populationSize; i++) {
            Solution sol = population.get(i);
            
            // Exclude self if the reference is in the population
            if (excludeSolution != null && sol == excludeSolution) {
                continue;
            }
            
            double objective = sol.getScore();
            double similarity;
            
            if (metricType.equals("Nodes")) {
                similarity = calculateSetSimilarity(populationNodeSets.get(i), referenceSet);
            } else {
                similarity = calculateSetSimilarity(populationEdgeSets.get(i), referenceSet);
            }
            
            objectives.add(objective);
            similarities.add(similarity);
        }
        
        double correlation = calculatePearsonCorrelation(objectives, similarities);
        return new AnalysisResult(objectives, similarities, correlation, metricType);
    }

    /**
     * Analyzes average similarity to all other solutions (Scenario 3).
     * Efficient O(N^2) implementation using pre-computed sets.
     */
    private AnalysisResult analyzeAverageSimilarity(String metricType) {
        List<Double> objectives = new ArrayList<>();
        List<Double> avgSimilarities = new ArrayList<>();
        
        boolean useNodes = metricType.equals("Nodes");
        
        for (int i = 0; i < populationSize; i++) {
            Solution sol = population.get(i);
            double objective = sol.getScore();
            
            Set<?> currentSet = useNodes ? populationNodeSets.get(i) : populationEdgeSets.get(i);
            
            double totalSimilarity = 0;
            int count = 0;
            
            for (int j = 0; j < populationSize; j++) {
                if (i == j) continue; // Exclude self
                
                Set<?> otherSet = useNodes ? populationNodeSets.get(j) : populationEdgeSets.get(j);
                totalSimilarity += calculateSetSimilarity(currentSet, otherSet);
                count++;
            }
            
            double avgSimilarity = count > 0 ? totalSimilarity / count : 0;
            
            objectives.add(objective);
            avgSimilarities.add(avgSimilarity);
        }
        
        double correlation = calculatePearsonCorrelation(objectives, avgSimilarities);
        return new AnalysisResult(objectives, avgSimilarities, correlation, metricType);
    }

    /**
     * Calculates the number of common elements between two sets.
     */
    private double calculateSetSimilarity(Set<?> set1, Set<?> set2) {
        // Create a copy to avoid modifying the original
        Set<?> intersection = new HashSet<>(set1);
        ((Set) intersection).retainAll(set2);
        return intersection.size();
    }

    /**
     * Calculates the Pearson correlation coefficient.
     */
    private double calculatePearsonCorrelation(List<Double> x, List<Double> y) {
        if (x.size() != y.size() || x.isEmpty()) {
            return 0;
        }

        int n = x.size();
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0, sumY2 = 0;

        for (int i = 0; i < n; i++) {
            double xi = x.get(i);
            double yi = y.get(i);
            sumX += xi;
            sumY += yi;
            sumXY += xi * yi;
            sumX2 += xi * xi;
            sumY2 += yi * yi;
        }

        double numerator = n * sumXY - sumX * sumY;
        double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));

        if (denominator == 0) return 0;
        return numerator / denominator;
    }

    /**
     * Generates and saves a scatter plot for an analysis result.
     */
    private void generateAndSavePlot(AnalysisResult result, String scenarioName, String outputDir) {
        String title = datasetName + " - " + scenarioName + " (r=" + String.format("%.4f", result.correlation) + ")";
        
        ConvexityPlotDrawer drawer = new ConvexityPlotDrawer(
                result.objectives,
                result.similarities,
                result.correlation,
                title
        );
        
        String filepath = outputDir + scenarioName + ".png";
        drawer.saveImage(filepath);
    }

    /**
     * Saves the correlation summary to a CSV file.
     */
    private void saveCSVSummary(List<String[]> data, String filepath) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filepath))) {
            for (String[] row : data) {
                writer.write(String.join(",", row));
                writer.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Internal class to hold analysis results.
     */
    private static class AnalysisResult {
        List<Double> objectives;
        List<Double> similarities;
        double correlation;
        String metricType;

        AnalysisResult(List<Double> objectives, List<Double> similarities, 
                      double correlation, String metricType) {
            this.objectives = objectives;
            this.similarities = similarities;
            this.correlation = correlation;
            this.metricType = metricType;
        }
    }
}
