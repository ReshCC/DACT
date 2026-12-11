package DACT_MIP;

import DACT_MODEL.Operation;
import DACT_MODEL.Problem;
//import DACT_MODEL.Solution;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class DACT_CMHlarge{
    public static void main(String args []){

        Scanner s= new Scanner(System.in);
        System.out.println("Enter block_size: \n");
        int block_size=s.nextInt();

        try (FileWriter summary = new FileWriter("results/summary"+block_size+".dat")){
            for(int n=1;n<2;n=n+1){
                long start_time = System.nanoTime();


                //System.out.println("Enter the number of jobs of each type A and B: \n");
                int na=n;
                int nb=n;
                //int block_size=nb;
                //block_size=na;

                //System.out.println("Enter H: \n");
                double H=800;

                List<Integer> Ajobs = new ArrayList<Integer>();
                List<Integer> Bjobs = new ArrayList<Integer>();
                List<Integer> Cjobs = new ArrayList<Integer>();//clean jobs

                //create model and return the problem
                Problem problem = Problem.define_CMHproblem(na,nb,Ajobs,Bjobs,Cjobs);
                double SOL[] = new double[5];
                //System.out.println("JOBS: "+problem.jobs.size());
                //for(int i=0;i<problem.jobs.size();i++){
                //System.out.println(problem.processes.get(problem.jobs.get(i).operations.get(0).get(0).process_id).process_name);
                //}

                System.out.println("Njobs: "+problem.jobs.size());

                int [][] Aik=new int[problem.operations.size()][problem.machines.size()];
                for(int i=0;i<problem.operations.size();i++){
                    for(int j=0;j<problem.machines.size();j++){
                        Aik[i][j]=0;
                    }
                }

                double []Ti=new double[problem.operations.size()];
                for(int i=0;i<problem.operations.size();i++){
                    Ti[i]=0.0;
                }

                double []Te=new double[problem.operations.size()];
                for(int i=0;i<problem.operations.size();i++){
                    Te[i]=0.0;
                }

                int[][]Bij=new int[problem.operations.size()][problem.operations.size()];
                for(int i=0;i<problem.operations.size();i++){
                    for(int j=0;j<problem.operations.size();j++){
                        Bij[i][j]=0;
                    }
                }

                int [][] Ld=new int[problem.jobs.size()][problem.jobs.size()];
                for(int i=0;i<problem.jobs.size();i++){
                    for(int j=0;j<problem.jobs.size();j++){
                        Ld[i][j]=0;
                    }
                }
                int [][] Lc=new int[problem.jobs.size()][problem.jobs.size()];
                for(int i=0;i<problem.jobs.size();i++){
                    for(int j=0;j<problem.jobs.size();j++){
                        Lc[i][j]=0;
                    }
                }
                int [][] Lb=new int[problem.jobs.size()][problem.jobs.size()];
                for(int i=0;i<problem.jobs.size();i++){
                    for(int j=0;j<problem.jobs.size();j++){
                        Lb[i][j]=0;
                    }
                }
                int [][] La=new int[problem.jobs.size()][problem.jobs.size()];
                for(int i=0;i<problem.jobs.size();i++){
                    for(int j=0;j<problem.jobs.size();j++){
                        La[i][j]=0;
                    }
                }
                List<Integer> block_jobs;
                int block=0;
                //System.out.println("Oper: "+ problem.processes.get(problem.operations.get(763).process_id).process_name+"-"+problem.operations.get(763).job_id);
                //System.out.println("Oper: "+ problem.processes.get(problem.operations.get(741).process_id).process_name+"-"+problem.operations.get(741).job_id);
                //System.out.println("Oper: "+ problem.processes.get(problem.operations.get(785).process_id).process_name+"-"+problem.operations.get(785).job_id);
                //System.out.println("\nAjobs"+Ajobs);
                //System.out.println("\nBjobs"+Bjobs);
                do{
                    System.out.println("\n\nBLOCK+"+block);
                    //create the list of block problems
                    block_jobs=new ArrayList<Integer>();
                    for(int b=block;b<Math.min(block+block_size,na);b++){
                        block_jobs.add(Ajobs.get(b));
                    }
                    for(int b=block;b<Math.min(block+block_size,nb);b++){
                        block_jobs.add(Bjobs.get(b));
                    }
                    for(Integer b: Cjobs){
                        if(problem.jobs.get(b).if_processed!=2){
                            block_jobs.add(b);
                        }
                    }
                    System.out.println(block_jobs);
                    for(Operation o: problem.operations){
                        if(o.job_id>problem.jobs.size()){
                            System.out.print(o.job_id+":"+problem.processes.get(o.process_id).process_name+"_");
                        }
                    }

                    //calling the MIP solver
                    SOL=MIPSolverGurobi_CMH.solver(problem,block,block_size, block_jobs,Ajobs,Bjobs,Cjobs,Aik, Ti,Te, Bij,La, Lb, Lc, Ld, (block+block_size)*H);
                    block=block+block_size;
                    //System.out.println("\nABsizes: "+Ajobs.size()+"_"+Bjobs.size());
                }while(block<nb);

                long Total_time = System.nanoTime() - start_time;
                System.out.println("\nTotal time: "+ (Total_time/1000000000.0)+"\nSOL: "+SOL);

                summary.write("("+na+","+nb+")"+"\t"+SOL[0]+"\t"+SOL[1]+"\t"+SOL[2]+"\t"+SOL[3]+"\t"+SOL[4]+"\t"+(Total_time/1000000000.0)+"\n");
                summary.flush();
            }

        }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
        }

    }
}
