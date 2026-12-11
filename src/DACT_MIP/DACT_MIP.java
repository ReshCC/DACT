package DACT_MIP;

import DACT_MODEL.Problem;

import java.util.Scanner;

public class DACT_MIP {
    public static void main(String args []){

        Scanner s= new Scanner(System.in);
        System.out.println("Enter na and nb: \n");
        int na=s.nextInt();
        int nb=s.nextInt();

        //create model and return the problem
        Problem problem = Problem.define_problem(na,nb);


        /*for(Process p: problem.processes){
            System.out.println(p.process_name+"--"+p.seq);
        }
        /*System.out.println(problem.jobs);
        for(int i=0;i<problem.jobs.size();i++){
            //System.out.println("job: "+problem.jobs.get(i).operations.size());

            for(int j=0;j<problem.jobs.get(i).operations.size();j++){
                System.out.println("job: "+problem.jobs.get(i).job_id+"--"+problem.jobs.get(i).operations.get(j));
            }
        }*/

        MIPSolverGurobi.solver(problem);
    }
}
