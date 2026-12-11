package IO;

import DACT_MODEL.Problem;
import DACT_MODEL.Sol;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.List;

public class HeuristicsSolProcess {

    public static void process(Problem problem,List<Sol> sols ) {
        String filePath = "Mantu_heuristic_results/schedule_ema_3A_3B_experiment_format.csv";
        System.out.println("READHEURISTICS_SOL");

        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;System.out.println("READHEURISTICS_SOL");

            br.readLine();
            while ((line = br.readLine()) != null) {

                // Split by tab (use "\\s+" if separated by spaces)
                String[] parts = line.split(",");

                if (parts.length >= 3) {

                    // Extract integer from "job_0"
                    String jobPart = parts[0];        // job_0
                    int j = Integer.parseInt(jobPart.split("_")[1]);

                    int stepid = Integer.parseInt(parts[1])-1;

                    // Extract xyz
                    String ops = parts[3];

                    // Extract 3
                    int mid = Integer.parseInt(parts[4]);

                    // Print to verify
                    System.out.println("\n\nj = " + j + "stepid="+stepid+", ops = " + ops + ", mid = " + mid);

                    if(j<6){
                        for(int oper=0;oper<problem.jobs.get(j).operations.get(stepid).size();oper++) {
                            System.out.println("j = " + j + "stepid="+stepid+", ops = " + ops + ", mid = " + mid);

                            if (problem.processes.get(problem.jobs.get(j).operations.get(stepid).get(oper).process_id).process_name.equals(ops)) {
                                Sol s = new Sol(j, problem.jobs.get(j).operations.get(stepid).get(oper).operation_id, stepid,mid);
                                sols.add(s);
                            }
                        }
                    }

                }
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
