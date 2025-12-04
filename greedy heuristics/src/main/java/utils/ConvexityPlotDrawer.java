package main.java.utils;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * A Swing component for drawing scatter plots of Fitness-Distance Correlation.
 * Similar to SolutionDrawer but for plotting objective values vs similarity scores.
 */
public class ConvexityPlotDrawer extends JPanel {

    private final List<Double> xValues; // Objective Score (fitness)
    private final List<Double> yValues; // Similarity Score (distance metric)
    private final double correlationCoefficient;
    private final String title;

    private int panelWidth = 800;
    private int panelHeight = 600;
    private int margin = 60;

    private double minX, maxX, minY, maxY;

    // Regression line parameters
    private double meanX, meanY;
    private double slope, intercept;

    public ConvexityPlotDrawer(List<Double> xValues, List<Double> yValues, 
                               double correlationCoefficient, String title) {
        this.xValues = xValues;
        this.yValues = yValues;
        this.correlationCoefficient = correlationCoefficient;
        this.title = title;
        this.setPreferredSize(new Dimension(panelWidth, panelHeight));
        this.setBackground(Color.WHITE);
        calculateBounds();
        calculateRegressionLine();
    }

    private void calculateBounds() {
        if (xValues.isEmpty() || yValues.isEmpty()) {
            minX = 0; maxX = 1;
            minY = 0; maxY = 1;
            return;
        }

        minX = Double.MAX_VALUE;
        maxX = Double.MIN_VALUE;
        minY = Double.MAX_VALUE;
        maxY = Double.MIN_VALUE;

        for (double x : xValues) {
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
        }

        for (double y : yValues) {
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }

        // Add some padding to bounds
        double xPadding = (maxX - minX) * 0.05;
        double yPadding = (maxY - minY) * 0.05;
        
        if (xPadding == 0) xPadding = 1;
        if (yPadding == 0) yPadding = 1;
        
        minX -= xPadding;
        maxX += xPadding;
        minY -= yPadding;
        maxY += yPadding;
    }

    private void calculateRegressionLine() {
        if (xValues.isEmpty() || yValues.isEmpty()) {
            meanX = 0; meanY = 0;
            slope = 0; intercept = 0;
            return;
        }

        int n = xValues.size();
        
        // Calculate means
        meanX = 0;
        meanY = 0;
        for (int i = 0; i < n; i++) {
            meanX += xValues.get(i);
            meanY += yValues.get(i);
        }
        meanX /= n;
        meanY /= n;

        // Calculate standard deviations
        double sumSqX = 0;
        double sumSqY = 0;
        for (int i = 0; i < n; i++) {
            sumSqX += Math.pow(xValues.get(i) - meanX, 2);
            sumSqY += Math.pow(yValues.get(i) - meanY, 2);
        }
        double stdX = Math.sqrt(sumSqX / n);
        double stdY = Math.sqrt(sumSqY / n);

        // Calculate slope using correlation: slope = r * (stdY / stdX)
        if (stdX > 0) {
            slope = correlationCoefficient * (stdY / stdX);
        } else {
            slope = 0;
        }
        
        // Calculate intercept: intercept = meanY - slope * meanX
        intercept = meanY - slope * meanX;
    }

    private int scaleX(double x) {
        double scale = (double) (panelWidth - 2 * margin) / (maxX - minX);
        return (int) ((x - minX) * scale + margin);
    }

    private int scaleY(double y) {
        double scale = (double) (panelHeight - 2 * margin) / (maxY - minY);
        return panelHeight - (int) ((y - minY) * scale + margin); // Inverted Y for screen coordinates
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Draw white background
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, panelWidth, panelHeight);

        // Draw the plot
        drawPlot(g2d);
    }

    private void drawAxisTicks(Graphics2D g2d) {
        g2d.setFont(new Font("Arial", Font.PLAIN, 9));
        
        int numTicks = 5;
        
        // X-axis ticks
        for (int i = 0; i <= numTicks; i++) {
            double value = minX + (maxX - minX) * i / numTicks;
            int px = scaleX(value);
            g2d.drawLine(px, panelHeight - margin, px, panelHeight - margin + 5);
            String label = String.format("%.0f", value);
            FontMetrics fm = g2d.getFontMetrics();
            int labelWidth = fm.stringWidth(label);
            g2d.drawString(label, px - labelWidth / 2, panelHeight - margin + 18);
        }
        
        // Y-axis ticks
        for (int i = 0; i <= numTicks; i++) {
            double value = minY + (maxY - minY) * i / numTicks;
            int py = scaleY(value);
            g2d.drawLine(margin - 5, py, margin, py);
            String label = String.format("%.1f", value);
            FontMetrics fm = g2d.getFontMetrics();
            int labelWidth = fm.stringWidth(label);
            g2d.drawString(label, margin - labelWidth - 8, py + 4);
        }
    }

    /**
     * Saves the rendered plot as a PNG image file.
     * @param filepath The path where the image will be saved
     */
    public void saveImage(String filepath) {
        // Create a buffered image with the panel's dimensions (RGB, no transparency)
        BufferedImage image = new BufferedImage(panelWidth, panelHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // Set rendering hints for better quality
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
        // Fill background with white first (critical for non-displayed components)
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, panelWidth, panelHeight);
        
        // Now draw the plot content directly
        drawPlot(g2d);
        
        g2d.dispose();

        try {
            File outputFile = new File(filepath);
            outputFile.getParentFile().mkdirs(); // Ensure directory exists
            ImageIO.write(image, "png", outputFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    /**
     * Core drawing logic - used by both paintComponent and saveImage.
     */
    private void drawPlot(Graphics2D g2d) {
        // Draw title
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        FontMetrics fm = g2d.getFontMetrics();
        int titleWidth = fm.stringWidth(title);
        g2d.drawString(title, (panelWidth - titleWidth) / 2, 20);

        // Draw axes
        g2d.setColor(Color.BLACK);
        g2d.setStroke(new BasicStroke(1.5f));
        
        // X-axis
        g2d.drawLine(margin, panelHeight - margin, panelWidth - margin, panelHeight - margin);
        // Y-axis
        g2d.drawLine(margin, margin, margin, panelHeight - margin);

        // Draw axis labels
        g2d.setFont(new Font("Arial", Font.PLAIN, 11));
        
        // X-axis label
        g2d.drawString("Objective Value (Score)", panelWidth / 2 - 60, panelHeight - 10);
        
        // Y-axis label (rotated)
        Graphics2D g2dCopy = (Graphics2D) g2d.create();
        g2dCopy.rotate(-Math.PI / 2);
        g2dCopy.drawString("Similarity", -panelHeight / 2 - 30, 15);
        g2dCopy.dispose();

        // Draw tick marks and values on axes
        drawAxisTicks(g2d);

        // Draw data points
        g2d.setColor(new Color(70, 130, 180)); // Steel blue (no transparency for RGB)
        for (int i = 0; i < xValues.size(); i++) {
            int px = scaleX(xValues.get(i));
            int py = scaleY(yValues.get(i));
            g2d.fillOval(px - 3, py - 3, 6, 6);
        }

        // Draw regression/trend line
        g2d.setColor(Color.RED);
        g2d.setStroke(new BasicStroke(2.0f));
        
        double lineY1 = slope * minX + intercept;
        double lineY2 = slope * maxX + intercept;
        
        int x1 = scaleX(minX);
        int y1 = scaleY(lineY1);
        int x2 = scaleX(maxX);
        int y2 = scaleY(lineY2);
        
        g2d.drawLine(x1, y1, x2, y2);

        // Draw correlation coefficient text
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 12));
        String corrText = String.format("r = %.4f", correlationCoefficient);
        g2d.drawString(corrText, panelWidth - margin - 80, margin + 20);
    }

    /**
     * Displays the plot in a JFrame window.
     */
    public void display() {
        JFrame frame = new JFrame(title);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.add(this);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
