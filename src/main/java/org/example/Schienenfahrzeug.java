package org.example;

import io.jenetics.Genotype;
import io.jenetics.engine.Engine;
import io.jenetics.engine.EvolutionResult;
import io.jenetics.ext.util.Tree;
import io.jenetics.prog.ProgramChromosome;
import io.jenetics.prog.ProgramGene;
import io.jenetics.prog.op.*;
import io.jenetics.util.ISeq;

public class Schienenfahrzeug {

    private static final double MAXIMALE_GESCHWINDIGKEIT = 120.0 / 3.6;
    private static final double GESAMT_STRECKE = 1000.0;

    // Gewichtungen
    private static final double GEWICHT_ENTFERNUNG = 10.0;
    private static final double GEWICHT_ZEIT = 0.5;
    private static final double GEWICHT_ENERGIE = 0.05;
    private static final double GEWICHT_KOMPLEXITAET = 100.0;
    private static final double BONUS_ZIEL_ERREICHT = 10000.0;

    public static void main(String[] args) {

        ISeq<Op<Double>> terminals = ISeq.of(
                Var.of("geschwindigkeit", 0),
                Var.of("distanzZumZiel", 1),
                Var.of("verbrauch", 2),
                Const.of(0.0),
                Const.of(1.0),
                Const.of(MAXIMALE_GESCHWINDIGKEIT),
                Const.of(GESAMT_STRECKE)
        );

        ISeq<Op<Double>> operations = ISeq.of(
                MathOp.ADD,
                MathOp.SUB,
                MathOp.MUL,
                MathOp.DIV,
                MathOp.MIN,
                MathOp.MAX
        );

        ProgramChromosome<Double> chromosome = ProgramChromosome.of(5, operations, terminals);
        Genotype<ProgramGene<Double>> genotype = Genotype.of(chromosome);

        Engine<ProgramGene<Double>, Double> engine = Engine
                .builder(Schienenfahrzeug::fitness, genotype)
                .build();

        System.out.println("Evolution startet");

        EvolutionResult<ProgramGene<Double>, Double> result = engine.stream()
                .limit(100)
                .peek(r -> {
                    if (r.generation() % 10 == 0 || r.generation() == 1) {
                        System.out.printf("Generation %3d | Fitness: %8.2f%n",
                                r.generation(), r.bestFitness());
                    }
                })
                .collect(EvolutionResult.toBestEvolutionResult());

        System.out.println("✅ Evolution abgeschlossen!");
        System.out.println(" ");
        System.out.printf("Beste Fitness: %.2f (Generation %d)%n",
                result.bestFitness(), result.generation());

        ProgramGene<Double> bestesProgramm = result.bestPhenotype().genotype().gene();

        // Baum-Darstellung
        System.out.println("\nBestes Programm (Baum-Darstellung):");
        System.out.println(programmAlsBaum(bestesProgramm));

        // Formel
        System.out.println("Als Formel:");
        System.out.println("v_neu = " + programmAlsFormel(bestesProgramm.root()));

        // Größe
        System.out.println("Programm-Größe: " + bestesProgramm.root().size() + " Knoten");

        // Simulation
        System.out.println("\n" + "=".repeat(50));
        System.out.println("🚂 Simulation der besten Lösung:");

        SimulationsErgebnis ergebnis = simuliereZugfahrt(bestesProgramm);

        System.out.printf("Endposition:    %8.2f m%n", ergebnis.position);
        System.out.printf("Benötigte Zeit: %8.2f s%n", ergebnis.zeit);
        System.out.printf("Energie:        %8.2f%n", ergebnis.energie);
        System.out.printf("Ziel erreicht:  %s%n",
                Math.abs(ergebnis.position - GESAMT_STRECKE) < 1.0 ? "JA" : "NEIN");
    }

    private static double fitness(Genotype<ProgramGene<Double>> genotype) {
        ProgramGene<Double> program = genotype.gene();

        double position = 0.0;
        double geschwindigkeit = 0.0;
        double zeit = 0.0;
        double energie = 0.0;

        final double ZEITSCHRITT = 1.0;
        final double MAX_ZEIT = 200.0;

        while (zeit < MAX_ZEIT) {
            double distanzZumZiel = GESAMT_STRECKE - position;
            Double[] args = {geschwindigkeit, distanzZumZiel, energie};

            double neueGeschwindigkeit = program.eval(args);

            if (Double.isNaN(neueGeschwindigkeit) || Double.isInfinite(neueGeschwindigkeit)) {
                return -10000.0;
            }

            neueGeschwindigkeit = Math.max(0.0, Math.min(neueGeschwindigkeit, MAXIMALE_GESCHWINDIGKEIT));

            geschwindigkeit = neueGeschwindigkeit;
            position += geschwindigkeit * ZEITSCHRITT;
            energie += geschwindigkeit * geschwindigkeit * ZEITSCHRITT;
            zeit += ZEITSCHRITT;

            if (Math.abs(geschwindigkeit) < 0.1 || position >= GESAMT_STRECKE) {
                break;
            }
        }

        double fitness = 10000.0;
        fitness -= Math.abs(GESAMT_STRECKE - position) * GEWICHT_ENTFERNUNG;
        fitness -= zeit * GEWICHT_ZEIT;
        fitness -= energie * GEWICHT_ENERGIE;

        if (Math.abs(position - GESAMT_STRECKE) < 1.0) {
            fitness += BONUS_ZIEL_ERREICHT;
        }

        // Bestrafung für Komplexität
        int programmGroesse = program.root().size();
        fitness -= programmGroesse * GEWICHT_KOMPLEXITAET;

        return fitness;
    }

    private static SimulationsErgebnis simuliereZugfahrt(ProgramGene<Double> program) {
        double position = 0.0;
        double geschwindigkeit = 0.0;
        double zeit = 0.0;
        double energie = 0.0;

        final double ZEITSCHRITT = 1.0;
        final double MAX_ZEIT = 200.0;

        while (zeit < MAX_ZEIT) {
            double distanzZumZiel = GESAMT_STRECKE - position;
            Double[] args = {geschwindigkeit, distanzZumZiel, energie};

            double neueGeschwindigkeit = program.eval(args);

            if (Double.isNaN(neueGeschwindigkeit) || Double.isInfinite(neueGeschwindigkeit)) {
                break;
            }

            neueGeschwindigkeit = Math.max(0.0, Math.min(neueGeschwindigkeit, MAXIMALE_GESCHWINDIGKEIT));

            geschwindigkeit = neueGeschwindigkeit;
            position += geschwindigkeit * ZEITSCHRITT;
            energie += geschwindigkeit * geschwindigkeit * ZEITSCHRITT;
            zeit += ZEITSCHRITT;

            if (Math.abs(geschwindigkeit) < 0.1 || position >= GESAMT_STRECKE) {
                break;
            }
        }

        return new SimulationsErgebnis(position, zeit, energie, geschwindigkeit);
    }

    private static String programmAlsFormel(Tree<Op<Double>, ?> tree) {
        Op<Double> op = tree.value();

        if (op == null) {
            return "null";
        }

        String name = op.name();

        if (name == null) {
            try {
                Double[] emptyArgs = {};
                double wert = op.apply(emptyArgs);
                return String.format("%.2f", wert);
            } catch (Exception e) {
                return "konstante";
            }
        }

        if (tree.childCount() == 0) {
            return name;
        }

        if (tree.childCount() == 1) {
            return name.toUpperCase() + "(" + programmAlsFormel(tree.childAt(0)) + ")";
        }

        if (tree.childCount() == 2) {
            String left = programmAlsFormel(tree.childAt(0));
            String right = programmAlsFormel(tree.childAt(1));

            String nameLower = name.toLowerCase();
            switch (nameLower) {
                case "add": return "(" + left + " + " + right + ")";
                case "sub": return "(" + left + " - " + right + ")";
                case "mul": return "(" + left + " * " + right + ")";
                case "div": return "(" + left + " / " + right + ")";
                case "min": return "MIN(" + left + ", " + right + ")";
                case "max": return "MAX(" + left + ", " + right + ")";
                default: return name.toUpperCase() + "(" + left + ", " + right + ")";
            }
        }

        return name;
    }

    private static String programmAlsBaum(ProgramGene<Double> program) {
        return baum(program.root(), "", true);
    }

    private static String baum(Tree<Op<Double>, ?> tree, String prefix, boolean isTail) {
        StringBuilder sb = new StringBuilder();

        Op<Double> op = tree.value();
        String name;

        if (op == null) {
            name = "null";
        } else if (op.name() == null) {
            try {
                Double[] emptyArgs = {};
                double wert = op.apply(emptyArgs);
                name = String.format("%.2f", wert);
            } catch (Exception e) {
                name = "konstante";
            }
        } else {
            name = op.name();
        }

        sb.append(prefix);
        sb.append(isTail ? "└── " : "├── ");
        sb.append(name);
        sb.append("\n");

        for (int i = 0; i < tree.childCount(); i++) {
            boolean isLast = (i == tree.childCount() - 1);
            sb.append(baum(
                    tree.childAt(i),
                    prefix + (isTail ? "    " : "│   "),
                    isLast
            ));
        }

        return sb.toString();
    }

    static class SimulationsErgebnis {
        final double position;
        final double zeit;
        final double energie;
        final double geschwindigkeit;

        SimulationsErgebnis(double position, double zeit, double energie, double geschwindigkeit) {
            this.position = position;
            this.zeit = zeit;
            this.energie = energie;
            this.geschwindigkeit = geschwindigkeit;
        }
    }
}