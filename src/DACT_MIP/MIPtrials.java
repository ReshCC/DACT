package DACT_MIP;

import DACT_MODEL.Process;
import DACT_MODEL.*;
import com.gurobi.gurobi.*;

import java.util.*;

import static java.lang.System.currentTimeMillis;
import static java.lang.System.exit;

public class MIPtrials {//implementing handshake times

    public static double solver(ProblemNC problem, int block, int block_size, List<Integer> block_jobs,List<Integer> Ajobs, List<Integer> Bjobs,List<Integer> Cjobs, int [][] Aik, double[]Ti,double[]Te, int[][]Bij, int[][]La, int[][]Lb, int[][]Lc, int[][]Ld, double H){
        double SOL=0;
        try{

            int M=problem.operations.size()*2;

            //create the base model
            GRBEnv env = new GRBEnv();
            /*env.set(GRB.StringParam.WLSAccessID, accessID);
            env.set(GRB.StringParam.WLSSecret, secretKey);
            env.set(GRB.StringParam.WLSToken, licenseID);*/

            GRBModel model = new GRBModel(env);
            model.set(GRB.StringAttr.ModelName,"DACT_CMH_MIP");

            //DEFINE BLOCK JOBS
            //set the if_processed tag of block jobs to 1
            for(Integer job_id: block_jobs){
                problem.jobs.get(job_id).if_processed=1;
            }

            //DEC VARS
            //cont variable for makespan
            GRBVar C = model.addVar(0, H,1, GRB.CONTINUOUS, "C");

            //int vars if an A or B job is assigned
            /*Map <Integer, GRBVar> y = new HashMap<Integer, GRBVar>();
            for(Integer job_id: block_jobs){
                if(problem.jobs.get(job_id).seq.equals("A") || problem.jobs.get(job_id).seq.equals("B")){
                    y.put(job_id,model.addVar(0,1, GRB.BINARY, "y_"+Integer.toString(job_id)));
                }
            }*/

            //cont variables for operation start times
            Map<Integer, GRBVar> ti = new HashMap<Integer, GRBVar>();
            for(Operation i: problem.operations){
                if(i.job_id<problem.jobs.size() && problem.jobs.get(i.job_id).if_processed==1){
                    ti.put(i.operation_id, model.addVar(0,H,0,GRB.CONTINUOUS,"t_"+Integer.toString(i.operation_id)));
                }else if(i.job_id>=problem.jobs.size()){
                    ti.put(i.operation_id, model.addVar(0, H,0,GRB.CONTINUOUS,"t_"+Integer.toString(i.operation_id)));
                }
            }

            //cont vars for operation end times
            Map<Integer, GRBVar> te = new HashMap<Integer, GRBVar>();
            for(Operation i: problem.operations){
                if(i.job_id<problem.jobs.size() && problem.jobs.get(i.job_id).if_processed==1){
                    te.put(i.operation_id, model.addVar(0,H,0,GRB.CONTINUOUS,"te_"+Integer.toString(i.operation_id)));
                }else if(i.job_id>=problem.jobs.size()){
                    te.put(i.operation_id, model.addVar(0, H,0,GRB.CONTINUOUS,"te_"+Integer.toString(i.operation_id)));
                }
            }

            /* for(Integer i: ti.keySet()){
                System.out.print(i+",");
            }*/
            //int variables alpha
            Map< Integer, GRBVar []> aik = new HashMap<Integer, GRBVar []> ();
            for(Operation i: problem.operations) {
                if (i.job_id >= problem.jobs.size()) {
                    GRBVar [] ai = new GRBVar[problem.machines.size()];
                    for(Machine k: problem.machines){
                        ai[k.machine_id]=(model.addVar(0,1,1, GRB.INTEGER, "a_"+Integer.toString(i.operation_id)+"_"+Integer.toString(k.machine_id)));
                        //ai[k.machine_id]=(model.addVar(0,1,1, GRB.CONTINUOUS, "a_"+Integer.toString(i.operation_id)+"_"+Integer.toString(k.machine_id)));

                    }
                    aik.put(i.operation_id,ai);
                }else if(i.job_id < problem.jobs.size() && problem.jobs.get(i.job_id).if_processed == 1){
                    GRBVar [] ai = new GRBVar[problem.machines.size()];
                    for(Machine k: problem.machines){
                        ai[k.machine_id]=(model.addVar(0,1,1, GRB.INTEGER, "a_"+Integer.toString(i.operation_id)+"_"+Integer.toString(k.machine_id)));
                        //ai[k.machine_id]=(model.addVar(0,1,1, GRB.CONTINUOUS, "a_"+Integer.toString(i.operation_id)+"_"+Integer.toString(k.machine_id)));
                    }
                    aik.put(i.operation_id,ai);
                }
            }

            //int vars beta
            Map<int[], GRBVar> bij = new HashMap<int[], GRBVar> ();
            int[] tup=new int[2];
            for(Operation i: problem.operations){
                if(i.job_id<problem.jobs.size()){
                    if(problem.jobs.get(i.job_id).if_processed!=0){
                        for(Operation j: problem.operations) {
                            if (j.job_id < problem.jobs.size()) {
                                if (problem.jobs.get(j.job_id).if_processed!=0) {
                                    if(!(problem.jobs.get(i.job_id).if_processed==2 && problem.jobs.get(j.job_id).if_processed==2)){
                                        //System.out.print("\nBIJ ASSGMNT1: "+i.operation_id+"-"+j.operation_id);
                                        HashSet s1 = new HashSet(problem.processes.get(i.process_id).eligible_machines);
                                        HashSet s2 = new HashSet(problem.processes.get(j.process_id).eligible_machines);
                                        s1.retainAll(s2);
                                        if (!s1.isEmpty()) {//these variables are relevant only when there are machines that are common for both the operations
                                            tup=new int[2];
                                            tup[0] = i.operation_id;
                                            tup[1] = j.operation_id;
                                            bij.put(tup, model.addVar(0, 1, 1, GRB.INTEGER, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                            //bij.put(tup, model.addVar(0, 1, 1, GRB.CONTINUOUS, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                            //System.out.print("---1ASSIGNED");
                                        }
                                    }
                                }
                            }else {
                                //System.out.print("\nBIJ ASSGMNT2: "+i.operation_id+"-"+j.operation_id);
                                HashSet s1 = new HashSet(problem.processes.get(i.process_id).eligible_machines);
                                HashSet s2 = new HashSet(problem.processes.get(j.process_id).eligible_machines);
                                s1.retainAll(s2);
                                if (!s1.isEmpty()) {//these variables are relevant only when there are machines that are common for both the operations
                                    tup=new int[2];
                                    tup[0] = i.operation_id;
                                    tup[1] = j.operation_id;
                                    bij.put(tup, model.addVar(0, 1, 1, GRB.INTEGER, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                    //bij.put(tup, model.addVar(0, 1, 1, GRB.CONTINUOUS, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                    //System.out.print("---2ASSIGNED");
                                }
                            }
                        }
                    }
                }else{
                    for(Operation j: problem.operations) {
                        if (j.job_id < problem.jobs.size()) {
                            if (problem.jobs.get(j.job_id).if_processed == 1 || problem.jobs.get(j.job_id).if_processed == 2 ) {
                                //System.out.print("\nBIJ ASSGMNT3: "+i.operation_id+"-"+j.operation_id);
                                HashSet s1 = new HashSet(problem.processes.get(i.process_id).eligible_machines);
                                HashSet s2 = new HashSet(problem.processes.get(j.process_id).eligible_machines);
                                s1.retainAll(s2);
                                if (!s1.isEmpty()) {//these variables are relevant only when there are machines that are common for both the operations
                                    tup=new int[2];
                                    tup[0] = i.operation_id;
                                    tup[1] = j.operation_id;
                                    bij.put(tup, model.addVar(0, 1, 1, GRB.INTEGER, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                    //bij.put(tup, model.addVar(0, 1, 1, GRB.CONTINUOUS, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                    //System.out.print("---3ASSIGNED");
                                }
                            }
                        } else {
                            //System.out.print("\nBIJ ASSGMNT4: "+i.operation_id+"-"+j.operation_id);
                            HashSet s1 = new HashSet(problem.processes.get(i.process_id).eligible_machines);
                            HashSet s2 = new HashSet(problem.processes.get(j.process_id).eligible_machines);
                            s1.retainAll(s2);
                            if (!s1.isEmpty()) {//these variables are relevant only when there are machines that are common for both the operations
                                tup=new int[2];
                                tup[0] = i.operation_id;
                                tup[1] = j.operation_id;
                                bij.put(tup, model.addVar(0, 1, 1, GRB.INTEGER, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                //bij.put(tup, model.addVar(0, 1, 1, GRB.CONTINUOUS, "b_" + Integer.toString(i.operation_id) + "_" + Integer.toString(j.operation_id)));
                                //System.out.print("---4ASSIGNED");
                            }
                        }
                    }
                }
            }

            /*for(int []ij:bij.keySet()){
                System.out.println(problem.operations.get(ij[0]).job_id+"-"+problem.operations.get(ij[1]).job_id);
            }*/

            //int variable chamber position: each job has a chamber position if it is processed in that chamber
            //position for job A:2-D list (job, label)
            /*Map< Integer, GRBVar []> la = new HashMap<Integer, GRBVar []> ();
            for(Job i: problem.jobs){
                if(i.if_processed==1){
                    GRBVar [] lai = new GRBVar[problem.jobs.size()];
                    for(int j=0;j<problem.jobs.size();j++){
                        lai[j]=model.addVar(0,1,1, GRB.BINARY, "la_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                        //lai[j]=model.addVar(0,1,1, GRB.CONTINUOUS, "la_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));

                    }
                    la.put(i.job_id,lai);
                }
            }

            Map< Integer, GRBVar []> lb = new HashMap<Integer, GRBVar []> ();
            for(Job i: problem.jobs){
                if(i.if_processed==1){
                    GRBVar [] lai = new GRBVar[problem.jobs.size()];
                    for(int j=0;j<problem.jobs.size();j++){
                        lai[j]=model.addVar(0,1,1, GRB.BINARY, "lb_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                        //lai[j]=model.addVar(0,1,1, GRB.CONTINUOUS, "lb_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                    }
                    lb.put(i.job_id,lai);
                }
            }
            Map< Integer, GRBVar []> lc = new HashMap<Integer, GRBVar []> ();
            for(Job i: problem.jobs){
                if(i.if_processed==1){
                    GRBVar [] lai = new GRBVar[problem.jobs.size()];
                    for(int j=0;j<problem.jobs.size();j++){
                        lai[j]=model.addVar(0,1,1, GRB.BINARY, "lc_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                        //lai[j]=model.addVar(0,1,1, GRB.CONTINUOUS, "lc_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));

                    }
                    lc.put(i.job_id,lai);
                }
            }
            Map< Integer, GRBVar []> ld = new HashMap<Integer, GRBVar []> ();
            for(Job i: problem.jobs){
                if(i.if_processed==1){
                    GRBVar [] lai = new GRBVar[problem.jobs.size()];
                    for(int j=0;j<problem.jobs.size();j++){
                        lai[j]=model.addVar(0,1,1, GRB.BINARY, "ld_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                        //lai[j]=model.addVar(0,1,1, GRB.CONTINUOUS, "ld_"+Integer.toString(i.job_id)+"_"+Integer.toString(j));
                    }
                    ld.put(i.job_id,lai);
                }
            }*/

            //setting ti=0 for the first task
            if(block==0){
                model.addConstr(ti.get(problem.jobs.get(0).operations.get(0).get(0).operation_id), GRB.EQUAL,0,"t0=0");
            }


            //valid inequality: bij+bji<=1, bii=0;
            for(int[]ij : bij.keySet()){

                if(ij[0]==ij[1]){
                    model.addConstr(bij.get(ij), GRB.EQUAL, 0, "bii=0");
                }
                for(int[]ji: bij.keySet()){
                    if(ij[0]==ji[1] && ij[1]==ji[0]){
                        GRBLinExpr c2 = new GRBLinExpr();
                        c2.addTerm(1,bij.get(ij));
                        c2.addTerm(1,bij.get(ji));
                        model.addConstr(c2,GRB.LESS_EQUAL,1,"bij+bji<=1");
                    }
                }
            }

            //valid inequality
            /*for(int[]ij : bij.keySet()){
                for(int[]kl : bij.keySet()){
                    if(ij[1]==kl[0]){
                        for(int[]il : bij.keySet()){
                            if(il[0]==ij[0] && il[1]==kl[1]){
                                GRBLinExpr c2 = new GRBLinExpr();
                                c2.addTerm(1,bij.get(ij));
                                c2.addTerm(1,bij.get(kl));
                                c2.addTerm(-1,bij.get(il));
                                //model.addConstr(c2,GRB.LESS_EQUAL,1,"ij,kl,il");
                            }
                        }

                    }
                }

            }*/


            //System.out.println("\nVars added" + System.nanoTime()/1000000000.0);

            //CONSTRAINTS

            //cosntraints0: (blocksize-1)*2 jobs are assigned
            /*GRBLinExpr c0 = new GRBLinExpr();
            for(Integer id: y.keySet()){
                c0.addTerm(1,y.get(id));
            }
            model.addConstr(c0, GRB.EQUAL,(block_size-1)*2 , "ysum");

            //constraints 1: link y and aik
            for(Integer o: aik.keySet()){
                if(problem.operations.get(o).job_id<problem.jobs.size()){
                    if(problem.jobs.get(problem.operations.get(o).job_id).seq.equals("A") || problem.jobs.get(problem.operations.get(o).job_id).seq.equals("B")){
                        for(Integer id: y.keySet()){
                            if(id == problem.operations.get(o).job_id){
                                for(int k=0;k<problem.machines.size();k++){
                                    GRBLinExpr c1 = new GRBLinExpr();
                                    c1.addTerm(1,aik.get(o)[k]);
                                    c1.addTerm(-1,y.get(id));
                                    model.addConstr(c1, GRB.LESS_EQUAL,0,"c1");
                                }
                            }
                        }
                    }
                }
            }*/

            //constraints 2: exactly one operation in each step of a job is assigned to a compatible machine
            for(Job j: problem.jobs){
                if((j.seq.equals("A") || j.seq.equals("B")) && j.if_processed==1){
                    for(int i=0;i<j.operations.size();i++) {//for each step of job j
                        GRBLinExpr c2 = new GRBLinExpr();
                        GRBLinExpr c2all = new GRBLinExpr();//no ineligible machines are assigned// or just not use those values in the end
                        for(Operation o: j.operations.get(i)) {
                            for(int k: problem.processes.get(o.process_id).eligible_machines) {
                                c2.addTerm(1, aik.get(o.operation_id)[k]);
                            }

                            for(Machine m: problem.machines) {
                                c2all.addTerm(1, aik.get(o.operation_id)[m.machine_id]);
                            }
                        }
                        model.addConstr(c2, GRB.EQUAL, 1, "c2"+Integer.toString(i));
                        model.addConstr(c2all, GRB.EQUAL, 1, "c2all"+Integer.toString(i));
                    }
                }
            }

            for(Integer o: aik.keySet()){
                GRBLinExpr c2 = new GRBLinExpr();
                for(int k=0;k<problem.machines.size();k++) {
                    c2.addTerm(1, aik.get(o)[k]);
                }
                model.addConstr(c2, GRB.LESS_EQUAL, 1, "c2_a"+Integer.toString(o));
            }
            //constraints 3: end time of an operation is greater than its start time + processing time
            for(int j: ti.keySet()){
                GRBLinExpr c3 = new GRBLinExpr();
                c3.addTerm(1,te.get(j));
                c3.addTerm(-1,ti.get(j));
                for(int m=0;m<problem.processes.get(problem.operations.get(j).process_id).eligible_machines.size();m++){
                    c3.addTerm(-problem.processes.get(problem.operations.get(j).process_id).processing_times.get(m),aik.get(j)[problem.processes.get(problem.operations.get(j).process_id).eligible_machines.get(m)]);
                }
                model.addConstr(c3,GRB.GREATER_EQUAL,0,"c3_st_time__End_time");
            }


            //constraints 3: start time of the operation in step i is greater than or equal to the start time of the operation in step i-1 plus its processing time,
            for(Job job: problem.jobs){
                if(job.if_processed==1){
                    if(job.seq.equals("A")){
                        for(int i=1;i<job.operations.size();i++){
                            for(int j=0;j<job.operations.get(i).size();j++){
                                Process p=problem.processes.get(job.operations.get(i).get(j).process_id);
                                if(Arrays.asList(1,2,3,5,6,7,8,11,15,17,18).contains(i)){
                                    //&& p.step_id!=9 && p.step_id!=10 && p.step_id!=12 && p.step_id!=13 &&
                                    for(int m=i-1;m>=0;m--){
                                        for(int k=0;k<job.operations.get(m).size();k++){
                                            GRBLinExpr c3 = new GRBLinExpr();

                                            c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                            for(int l=0;l<problem.processes.get(job.operations.get(m).get(k).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(m).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(m).get(k).operation_id)[problem.processes.get(job.operations.get(m).get(k).process_id).eligible_machines.get(l)]);
                                            }

                                            c3.addTerm(-1,ti.get(job.operations.get(m).get(k).operation_id));
                                            model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3A");
                                        }
                                    }
                                }else if(Arrays.asList(9,12).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();

                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,ti.get(job.operations.get(i-1).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,ti.get(job.operations.get(i-1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }else if(Arrays.asList(10,13).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        for(int ll=0;ll<job.operations.get(i-2).size();ll++){
                                            GRBLinExpr c3 = new GRBLinExpr();

                                            c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                            for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(i-1).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            }

                                            for(int l=0;l<problem.processes.get(job.operations.get(i-2).get(ll).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(i-2).get(ll).process_id).processing_times.get(l), aik.get(job.operations.get(i-2).get(ll).operation_id)[problem.processes.get(job.operations.get(i-2).get(ll).process_id).eligible_machines.get(l)]);
                                            }

                                            c3.addTerm(-1,ti.get(job.operations.get(i-2).get(ll).operation_id));
                                            model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3A");

                                        }
                                    }
                                }

                                //start time of i is equal to the end time of i-1 step operation
                                if(Arrays.asList(1,2,3,6,8,11,16,17,18).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();
                                        double lhsa=0;
                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i-1).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i-1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //in some operations, custom: start time of i is equal to the end time of i-2 step operation
                                if(Arrays.asList(5,15).contains(i)){
                                    for(int k=0;k<job.operations.get(i-2).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();
                                        double lhsa=0;
                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i-2).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i-2).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-2).get(k).operation_id)[problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-2).get(k).operation_id)[problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //end times: custom for certain operations: end time is the end time of the next step operation
                                if(Arrays.asList(4,6,9,12,14).contains(i)){
                                    for(int k=0;k<job.operations.get(i+1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();

                                        c3a.addTerm(1,te.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i+1).get(k).operation_id));

                                        c3a2.addTerm(-1,te.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i+1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i+1).get(k).operation_id)[problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i+1).get(k).operation_id)[problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //end time is equal to the start time + process times
                                if(Arrays.asList(8,11).contains(i)){
                                    GRBLinExpr c3 = new GRBLinExpr();
                                    c3.addTerm(1,te.get(job.operations.get(i).get(j).operation_id));

                                    for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                        c3.addTerm((-1)*problem.processes.get(job.operations.get(i).get(j).process_id).processing_times.get(l), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                    }

                                    c3.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                    model.addConstr(c3, GRB.EQUAL, 0, "c3A");
                                }
                            }
                        }
                    }
                    if(job.seq.equals("B")){
                        for(int i=1;i<job.operations.size();i++){
                            for(int j=0;j<job.operations.get(i).size();j++){
                                Process p=problem.processes.get(job.operations.get(i).get(j).process_id);
                                if(Arrays.asList(1,2,3,5,6,7,8,12,14,15).contains(i)){
                                    //&& p.step_id!=9 && p.step_id!=10 && p.step_id!=12 && p.step_id!=13 &&
                                    for(int m=i-1;m>=0;m--){
                                        for(int k=0;k<job.operations.get(m).size();k++){
                                            GRBLinExpr c3 = new GRBLinExpr();

                                            c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                            for(int l=0;l<problem.processes.get(job.operations.get(m).get(k).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(m).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(m).get(k).operation_id)[problem.processes.get(job.operations.get(m).get(k).process_id).eligible_machines.get(l)]);
                                            }

                                            c3.addTerm(-1,ti.get(job.operations.get(m).get(k).operation_id));
                                            model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3A");

                                        }
                                    }
                                }else if(Arrays.asList(9).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();

                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,ti.get(job.operations.get(i-1).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,ti.get(job.operations.get(i-1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }else if(Arrays.asList(10).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        for(int ll=0;ll<job.operations.get(i-2).size();ll++){
                                            GRBLinExpr c3 = new GRBLinExpr();

                                            c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                            for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(i-1).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            }

                                            for(int l=0;l<problem.processes.get(job.operations.get(i-2).get(ll).process_id).eligible_machines.size();l++){
                                                c3.addTerm((-1)*problem.processes.get(job.operations.get(i-2).get(ll).process_id).processing_times.get(l), aik.get(job.operations.get(i-2).get(ll).operation_id)[problem.processes.get(job.operations.get(i-2).get(ll).process_id).eligible_machines.get(l)]);
                                            }

                                            c3.addTerm(-1,ti.get(job.operations.get(i-2).get(ll).operation_id));
                                            model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3A");

                                        }
                                    }
                                }

                                //start time of i is equal to the end time of i-1 step operation
                                if(Arrays.asList(1,2,3,6,8,13,14,15).contains(i)){
                                    for(int k=0;k<job.operations.get(i-1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();
                                        double lhsa=0;
                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i-1).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i-1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-1).get(k).operation_id)[problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //in some operations, custom: start time of i is equal to the end time of i-2 step operation
                                if(Arrays.asList(5,12).contains(i)){
                                    for(int k=0;k<job.operations.get(i-2).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();
                                        double lhsa=0;
                                        c3a.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i-2).get(k).operation_id));

                                        c3a2.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i-2).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i-2).get(k).operation_id)[problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i-2).get(k).operation_id)[problem.processes.get(job.operations.get(i-2).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //end times: custom for certain operations: end time is the end time of the next step operation
                                if(Arrays.asList(4,6,9,11).contains(i)){
                                    for(int k=0;k<job.operations.get(i+1).size();k++){
                                        GRBLinExpr c3a = new GRBLinExpr();
                                        GRBLinExpr c3a2 = new GRBLinExpr();

                                        c3a.addTerm(1,te.get(job.operations.get(i).get(j).operation_id));
                                        c3a.addTerm(-1,te.get(job.operations.get(i+1).get(k).operation_id));

                                        c3a2.addTerm(-1,te.get(job.operations.get(i).get(j).operation_id));
                                        c3a2.addTerm(1,te.get(job.operations.get(i+1).get(k).operation_id));

                                        for(int l=0;l<problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i+1).get(k).operation_id)[problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i+1).get(k).operation_id)[problem.processes.get(job.operations.get(i+1).get(k).process_id).eligible_machines.get(l)]);

                                        }

                                        for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                            c3a.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                            c3a2.addTerm((H), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                        }
                                        model.addConstr(c3a, GRB.LESS_EQUAL, 2*H, "c3Aa");
                                        model.addConstr(c3a2, GRB.LESS_EQUAL, 2*H, "c3A2a");
                                    }
                                }

                                //end time is equal to the start time + process times
                                if(Arrays.asList(8).contains(i)){
                                    GRBLinExpr c3 = new GRBLinExpr();
                                    c3.addTerm(1,te.get(job.operations.get(i).get(j).operation_id));

                                    for(int l=0;l<problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.size();l++){
                                        c3.addTerm((-1)*problem.processes.get(job.operations.get(i).get(j).process_id).processing_times.get(l), aik.get(job.operations.get(i).get(j).operation_id)[problem.processes.get(job.operations.get(i).get(j).process_id).eligible_machines.get(l)]);
                                    }

                                    c3.addTerm(-1,ti.get(job.operations.get(i).get(j).operation_id));
                                    model.addConstr(c3, GRB.EQUAL, 0, "c3A");
                                }
                            }
                        }
                    }
                }
            }
            //System.out.println("\nassgmt constrs added" + System.nanoTime()/1000000000.0);

            //constraints 4: operations assigned to the same machine if i happens after j
            //constraints 5-c42: operations assigned to the same machine if j happens after i
            //c4a and c42a: same constraints in terms of the end time vars

            for (int[] ij: bij.keySet()){
                //System.out.println("BIJ"+ij[0]+"--"+ij[1]);
                Operation i=problem.operations.get(ij[0]);
                Operation j=problem.operations.get(ij[1]);
                if(i.operation_id!=j.operation_id){
                    for(int k=0;k<problem.processes.get(i.process_id).eligible_machines.size();k++){
                        for(int kk=0;kk<problem.processes.get(j.process_id).eligible_machines.size();kk++){
                            if(problem.processes.get(i.process_id).eligible_machines.get(k)== problem.processes.get(j.process_id).eligible_machines.get(kk)){
                                GRBLinExpr c4 = new GRBLinExpr();
                                GRBLinExpr c42 = new GRBLinExpr();
                                double LHS=0;
                                double LHS2=0;

                                GRBLinExpr c4a = new GRBLinExpr();
                                GRBLinExpr c42a = new GRBLinExpr();
                                double LHSa=0;
                                double LHS2a=0;
                                //System.out.println("S1C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                int proc=0;
                                if(i.job_id<problem.jobs.size()){
                                    if(problem.jobs.get(i.job_id).if_processed==2){
                                        proc=1;
                                        LHS=LHS+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS2=LHS2+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS=LHS-Ti[i.operation_id];
                                        LHS2=LHS2+Ti[i.operation_id];//System.out.println("Starttimei-"+i+":"+Ti[i.operation_id]);


                                        LHSa=LHSa+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS2a=LHS2a+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHSa=LHSa-Ti[i.operation_id];
                                        LHS2a=LHS2a+Te[i.operation_id];
                                    }
                                }
                                if(proc==0){
                                    c4.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c42.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c4.addTerm(-1,ti.get(i.operation_id));//System.out.println("TII-J"+ti.get(i.operation_id));
                                    c42.addTerm(1,ti.get(i.operation_id));//System.out.println("S3C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                    c4a.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c42a.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c4a.addTerm(-1,ti.get(i.operation_id));//System.out.println("TII-J"+ti.get(i.operation_id));
                                    c42a.addTerm(1,te.get(i.operation_id));//System.out.println("S3C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                }

                                proc=0;
                                if(j.job_id<problem.jobs.size()){
                                    if(problem.jobs.get(j.job_id).if_processed==2){
                                        proc=1;
                                        LHS=LHS+Ti[j.operation_id];
                                        LHS=LHS+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHS2=LHS2-Ti[j.operation_id]; //System.out.println("Starttimej-"+j+":"+Ti[j.operation_id]);
                                        LHS2=LHS2+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHSa=LHSa+Te[j.operation_id];
                                        LHSa=LHSa+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHS2a=LHS2a-Ti[j.operation_id];
                                        LHS2a=LHS2a+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                    }
                                }
                                if(proc==0){
                                    c4.addTerm(1,ti.get(j.operation_id));//System.out.println(problem.jobs.get(j.job_id).if_processed);
                                    c4.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c42.addTerm(-1,ti.get(j.operation_id));
                                    c42.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c4a.addTerm(1,te.get(j.operation_id));//System.out.println(problem.jobs.get(j.job_id).if_processed);
                                    c4a.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c42a.addTerm(-1,ti.get(j.operation_id));
                                    c42a.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);
                                }

                                c4.addTerm( -H,bij.get(ij));
                                model.addConstr(c4,GRB.LESS_EQUAL,(2*H-problem.processes.get(j.process_id).processing_times.get(kk)-LHS), "c4-1");

                                c42.addTerm(H,bij.get(ij));
                                //model.addConstr(c42,GRB.LESS_EQUAL,(3*H-problem.processes.get(i.process_id).processing_times.get(k)-LHS2), "c4-2_"+LHS2+"_"+H+"_"+problem.processes.get(i.process_id).processing_times.get(k)+"_"+j+"_"+Ti[i.operation_id]+"_RHS_"+(3*H-problem.processes.get(i.process_id).processing_times.get(k)-LHS2));
                                model.addConstr(c42,GRB.LESS_EQUAL,(3*H-problem.processes.get(i.process_id).processing_times.get(k)-LHS2), "c4-2_");

                                c4a.addTerm( -H,bij.get(ij));
                                model.addConstr(c4a,GRB.LESS_EQUAL,(2*H-LHS), "c4a-1b1b2");

                                c42a.addTerm(H,bij.get(ij));
                                model.addConstr(c42a,GRB.LESS_EQUAL,(3*H-LHS2), "c4a-2b1b2");
                            }
                        }
                    }
                }
            }

            //constraints 4b1b2: operations assigned to the same machine if i happens after j
            //constraints 5-c42b1b2: operations assigned to the same machine if j happens after i
            for (int[] ij: bij.keySet()){
                //System.out.println("BIJ"+ij[0]+"--"+ij[1]);
                Operation i=problem.operations.get(ij[0]);
                Operation j=problem.operations.get(ij[1]);
                if(i.operation_id!=j.operation_id){
                    for(int k=0;k<problem.processes.get(i.process_id).eligible_machines.size();k++){
                        for(int kk=0;kk<problem.processes.get(j.process_id).eligible_machines.size();kk++){
                            if((problem.processes.get(i.process_id).eligible_machines.get(k)== 4 || problem.processes.get(i.process_id).eligible_machines.get(k)== 5) && (problem.processes.get(j.process_id).eligible_machines.get(kk)==4 || problem.processes.get(j.process_id).eligible_machines.get(kk)==5 )){
                                GRBLinExpr c4 = new GRBLinExpr();
                                GRBLinExpr c42 = new GRBLinExpr();
                                double LHS=0;
                                double LHS2=0;

                                GRBLinExpr c4a = new GRBLinExpr();
                                GRBLinExpr c42a = new GRBLinExpr();
                                double LHSa=0;
                                double LHS2a=0;

                                //System.out.println("S1C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                int proc=0;
                                if(i.job_id<problem.jobs.size()){
                                    if(problem.jobs.get(i.job_id).if_processed==2){
                                        proc=1;
                                        LHS=LHS+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS2=LHS2+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS=LHS-Ti[i.operation_id];
                                        LHS2=LHS2+Ti[i.operation_id];

                                        LHSa=LHSa+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHS2a=LHS2a+H*Aik[i.operation_id][problem.processes.get(i.process_id).eligible_machines.get(k)];
                                        LHSa=LHSa-Ti[i.operation_id];
                                        LHS2a=LHS2a+Te[i.operation_id];
                                    }
                                }
                                if(proc==0){
                                    c4.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c42.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c4.addTerm(-1,ti.get(i.operation_id));//System.out.println("TII-J"+ti.get(i.operation_id));
                                    c42.addTerm(1,ti.get(i.operation_id));//System.out.println("S3C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                    c4a.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c42a.addTerm(H,aik.get(i.operation_id)[problem.processes.get(i.process_id).eligible_machines.get(k)]);
                                    c4a.addTerm(-1,ti.get(i.operation_id));//System.out.println("TII-J"+ti.get(i.operation_id));
                                    c42a.addTerm(1,te.get(i.operation_id));//System.out.println("S3C4-1 "+problem.jobs.size()+"--"+i.job_id+"--"+j.job_id);

                                }

                                proc=0;
                                if(j.job_id<problem.jobs.size()){
                                    if(problem.jobs.get(j.job_id).if_processed==2){
                                        proc=1;
                                        LHS=LHS+Ti[j.operation_id];
                                        LHS=LHS+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHS2=LHS2-Ti[j.operation_id];
                                        LHS2=LHS2+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHSa=LHSa+Te[j.operation_id];
                                        LHSa=LHSa+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                        LHS2a=LHS2a-Ti[j.operation_id];
                                        LHS2a=LHS2a+H*Aik[j.operation_id][problem.processes.get(j.process_id).eligible_machines.get(kk)];

                                    }
                                }
                                if(proc==0){
                                    c4.addTerm(1,ti.get(j.operation_id));//System.out.println(problem.jobs.get(j.job_id).if_processed);
                                    c4.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c42.addTerm(-1,ti.get(j.operation_id));
                                    c42.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c4a.addTerm(1,te.get(j.operation_id));//System.out.println(problem.jobs.get(j.job_id).if_processed);
                                    c4a.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);

                                    c42a.addTerm(-1,ti.get(j.operation_id));
                                    c42a.addTerm(H,aik.get(j.operation_id)[problem.processes.get(j.process_id).eligible_machines.get(kk)]);
                                }

                                c4.addTerm( -H,bij.get(ij));
                                model.addConstr(c4,GRB.LESS_EQUAL,(2*H-problem.processes.get(j.process_id).processing_times.get(kk)-LHS), "c4-1b1b2");

                                c42.addTerm(H,bij.get(ij));
                                model.addConstr(c42,GRB.LESS_EQUAL,(3*H-problem.processes.get(i.process_id).processing_times.get(k)-LHS2), "c4-2b1b2");

                                c4a.addTerm( -H,bij.get(ij));
                                model.addConstr(c4a,GRB.LESS_EQUAL,(2*H-LHS), "c4a-1b1b2");

                                c42a.addTerm(H,bij.get(ij));
                                model.addConstr(c42a,GRB.LESS_EQUAL,(3*H-LHS2), "c4a-2b1b2");
                            }
                        }
                    }
                }
            }

            //System.out.println("\nbij1 constrs added" + System.nanoTime()/1000000000.0);

            //System.out.println("\nbij2 constrs added" + System.nanoTime()/1000000000.0);
            //constraints 6: define C
            for(Integer o: aik.keySet()){
                GRBLinExpr c6 = new GRBLinExpr();
                c6.addTerm(1,ti.get(o));
                for(int k=0;k<problem.processes.get(problem.operations.get(o).process_id).eligible_machines.size();k++){
                    c6.addTerm(problem.processes.get(problem.operations.get(o).process_id).processing_times.get(k), aik.get(o)[problem.processes.get(problem.operations.get(o).process_id).eligible_machines.get(k)]);
                }
                c6.addTerm(-1,C);
                model.addConstr(c6, GRB.LESS_EQUAL,0,"c6"+Integer.toString(o));
            }

            //System.out.println("\nInitial constrs added" + System.nanoTime()/1000000000.0);

            for(Job j: problem.jobs){//for all jobs
                if(j.seq.equals("A") && j.if_processed==1){

                    //constraints 7: LL vent and put to LL compatibility
                    //LLA, automatically implies ll vent B means put to LLB, all constraints therefore only written for LLA
                    GRBLinExpr c7a = new GRBLinExpr();
                    c7a.addTerm(1,aik.get(j.operations.get(4).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c7a.addTerm(-1,aik.get(j.operations.get(5).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c7a, GRB.EQUAL,0,"c7a"+Integer.toString(j.job_id));

                    //constraints 8: put to LL and LL pump compatib0
                    //LLA
                    GRBLinExpr c8a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c8a.addTerm(1,aik.get(j.operations.get(5).get(0).operation_id)[m.machine_id]);
                    }
                    c8a.addTerm(-1,aik.get(j.operations.get(6).get(0).operation_id)[2]);
                    model.addConstr(c8a, GRB.EQUAL,0,"c8a"+Integer.toString(j.job_id));

                    //constraints 9: LL pump and get from LL
                    //LLA
                    GRBLinExpr c9a = new GRBLinExpr();
                    c9a.addTerm(1,aik.get(j.operations.get(6).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c9a.addTerm(-1,aik.get(j.operations.get(7).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c9a, GRB.EQUAL,0,"c9a"+Integer.toString(j.job_id));

                    //constraints 10: get from LL and put to CH - blade compatibility
                    //writing for B1
                    GRBLinExpr c10b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(7).size();i++){
                        c10b1.addTerm(1,aik.get(j.operations.get(7).get(i).operation_id)[4]);
                    }
                    for(int i=0;i<j.operations.get(8).size();i++){
                        c10b1.addTerm(-1,aik.get(j.operations.get(8).get(i).operation_id)[4]);
                    }
                    model.addConstr(c10b1, GRB.EQUAL,0,"c10b1"+Integer.toString(j.job_id));

                    //constraints 11: put to CH, CH compatibility
                    //writing for CHA
                    GRBLinExpr c11a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c11a.addTerm(1,aik.get(j.operations.get(8).get(0).operation_id)[m.machine_id]);
                    }
                    c11a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id)[6]);
                    model.addConstr(c11a, GRB.EQUAL,0,"c11a"+Integer.toString(j.job_id));

                    //constraints 12: CH and get from CH compatibility
                    //CHA
                    GRBLinExpr c12a = new GRBLinExpr();
                    c12a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id)[6]);
                    for(Machine m: problem.machines){
                        c12a.addTerm(1,aik.get(j.operations.get(10).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c12a, GRB.EQUAL,0,"c12a"+Integer.toString(j.job_id));

                    //constraints 13: get from CHAB and put to CHCD - blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c13b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(10).size();i++){
                        c13b1.addTerm(1,aik.get(j.operations.get(10).get(i).operation_id)[4]);
                    }
                    for(int i=0;i<j.operations.get(11).size();i++){
                        c13b1.addTerm(-1,aik.get(j.operations.get(11).get(i).operation_id)[4]);
                    }
                    model.addConstr(c13b1, GRB.EQUAL,0,"c13b1"+Integer.toString(j.job_id));

                    //constraints 14: put to CHCD, CHCD compatibility
                    //writing for CHC
                    GRBLinExpr c14c = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c14c.addTerm(1,aik.get(j.operations.get(11).get(0).operation_id)[m.machine_id]);
                    }
                    c14c.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id)[8]);
                    model.addConstr(c14c, GRB.EQUAL,0,"c14c"+Integer.toString(j.job_id));

                    //constraints 15: CHCD process and get from CH compatibility
                    //CHC
                    GRBLinExpr c15c = new GRBLinExpr();
                    c15c.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id)[8]);
                    for(Machine m: problem.machines){
                        c15c.addTerm(1,aik.get(j.operations.get(13).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c15c, GRB.EQUAL,0,"c15c"+Integer.toString(j.job_id));

                    //constraints 16: get from CHCD and put to LL blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c16b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(13).size();i++){
                        c16b1.addTerm(1,aik.get(j.operations.get(13).get(i).operation_id)[4]);
                    }
                    for(int i=0;i<j.operations.get(15).size();i++){
                        c16b1.addTerm(-1,aik.get(j.operations.get(15).get(i).operation_id)[4]);
                    }
                    model.addConstr(c16b1, GRB.EQUAL,0,"c16b1"+Integer.toString(j.job_id));

                    //constraints 17: LL pump and put to LL compatibility
                    GRBLinExpr c17a = new GRBLinExpr();
                    c17a.addTerm(1,aik.get(j.operations.get(14).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c17a.addTerm(-1,aik.get(j.operations.get(15).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c17a, GRB.EQUAL,0,"c17a"+Integer.toString(j.job_id));

                    //constraints 18: put to LL and LL vent compatibility
                    //LLA
                    GRBLinExpr c18a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c18a.addTerm(1,aik.get(j.operations.get(15).get(0).operation_id)[m.machine_id]);
                    }
                    c18a.addTerm(-1,aik.get(j.operations.get(16).get(0).operation_id)[2]);
                    model.addConstr(c18a, GRB.EQUAL,0,"c18a"+Integer.toString(j.job_id));

                    //constraints 19: LL vent and get from LL
                    //LLA
                    GRBLinExpr c19a = new GRBLinExpr();
                    c19a.addTerm(1,aik.get(j.operations.get(16).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c19a.addTerm(-1,aik.get(j.operations.get(17).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c19a, GRB.EQUAL,0,"c19a"+Integer.toString(j.job_id));
                }

                if(j.seq.equals("B")&& j.if_processed==1){
                    //constraints 7: LL vent and put to LL compatibility
                    //LLA, automatically implies ll vent B means put to LLB, all constraints therefore only written for LLA
                    GRBLinExpr c7a = new GRBLinExpr();
                    c7a.addTerm(1,aik.get(j.operations.get(4).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c7a.addTerm(-1,aik.get(j.operations.get(5).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c7a, GRB.EQUAL,0,"c7aB"+Integer.toString(j.job_id));

                    //constraints 8: put to LL and LL pump compatibility
                    //LLA
                    GRBLinExpr c8a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c8a.addTerm(1,aik.get(j.operations.get(5).get(0).operation_id)[m.machine_id]);
                    }
                    c8a.addTerm(-1,aik.get(j.operations.get(6).get(0).operation_id)[2]);
                    model.addConstr(c8a, GRB.EQUAL,0,"c8aB"+Integer.toString(j.job_id));

                    //constraints 9: LL pump and get from LL
                    //LLA
                    GRBLinExpr c9a = new GRBLinExpr();
                    c9a.addTerm(1,aik.get(j.operations.get(6).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c9a.addTerm(-1,aik.get(j.operations.get(7).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c9a, GRB.EQUAL,0,"c9aB"+Integer.toString(j.job_id));

                    //constraints 10: get from LL and put to CH - blade compatibility
                    //writing for B1
                    GRBLinExpr c10b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(7).size();i++){
                        c10b1.addTerm(1,aik.get(j.operations.get(7).get(i).operation_id)[4]);
                    }
                    for(int i=0;i<j.operations.get(8).size();i++){
                        c10b1.addTerm(-1,aik.get(j.operations.get(8).get(i).operation_id)[4]);
                    }
                    model.addConstr(c10b1, GRB.EQUAL,0,"c10b1B"+Integer.toString(j.job_id));

                    //constraints 11: put to CH, CH compatibility
                    //writing for CHC
                    GRBLinExpr c11a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c11a.addTerm(1,aik.get(j.operations.get(8).get(0).operation_id)[m.machine_id]);
                    }
                    c11a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id)[8]);
                    model.addConstr(c11a, GRB.EQUAL,0,"c11aB"+Integer.toString(j.job_id));

                    //constraints 12: CH and get from CH compatibility
                    //CHC
                    GRBLinExpr c12a = new GRBLinExpr();
                    c12a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id)[8]);
                    for(Machine m: problem.machines){
                        c12a.addTerm(1,aik.get(j.operations.get(10).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c12a, GRB.EQUAL,0,"c12aB"+Integer.toString(j.job_id));

                    //constraints 16: get from CHCD and put to LL blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c16b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(10).size();i++){
                        c16b1.addTerm(1,aik.get(j.operations.get(10).get(i).operation_id)[4]);
                    }
                    for(int i=0;i<j.operations.get(12).size();i++){
                        c16b1.addTerm(-1,aik.get(j.operations.get(12).get(i).operation_id)[4]);
                    }
                    model.addConstr(c16b1, GRB.EQUAL,0,"c16b1B"+Integer.toString(j.job_id));

                    //constraints 17: LL pump and put to LL compatibility
                    GRBLinExpr c17a = new GRBLinExpr();
                    c17a.addTerm(1,aik.get(j.operations.get(12).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c17a.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c17a, GRB.EQUAL,0,"c17aB"+Integer.toString(j.job_id));

                    //constraints 18: put to LL and LL vent compatibility
                    //LLA
                    GRBLinExpr c18a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c18a.addTerm(1,aik.get(j.operations.get(12).get(0).operation_id)[m.machine_id]);
                    }
                    c18a.addTerm(-1,aik.get(j.operations.get(13).get(0).operation_id)[2]);
                    model.addConstr(c18a, GRB.EQUAL,0,"c18aB"+Integer.toString(j.job_id));

                    //constraints 19: LL vent and get from LL
                    //LLA
                    GRBLinExpr c19a = new GRBLinExpr();
                    c19a.addTerm(1,aik.get(j.operations.get(13).get(0).operation_id)[2]);
                    for(Machine m: problem.machines){
                        c19a.addTerm(-1,aik.get(j.operations.get(14).get(0).operation_id)[m.machine_id]);
                    }
                    model.addConstr(c19a, GRB.EQUAL,0,"c19aB"+Integer.toString(j.job_id));
                }
            }
            //System.out.println("\nCompat  constrs added" + System.nanoTime()/1000000000.0);

            //constraints 20: symmetry breaking - identical jobs start in lexicographic order for each sequence
            for(int i=0;i<problem.jobs.size()-1;i++){
                if(problem.jobs.get(i).seq.equals("A") ||problem.jobs.get(i).seq.equals("B") ){
                    for(int j=i+1;j<problem.jobs.size();j++){
                        if(problem.jobs.get(j).seq.equals("A") ||problem.jobs.get(j).seq.equals("B") ){
                            if(problem.jobs.get(i).seq.equals(problem.jobs.get(j).seq) && (problem.jobs.get(i).if_processed!=0) && (problem.jobs.get(j).if_processed!=0) ){
                                GRBLinExpr c7 = new GRBLinExpr();
                                double lhs=0;
                                if(problem.jobs.get(i).if_processed==1){
                                    c7.addTerm(1,ti.get(problem.jobs.get(i).operations.get(0).get(0).operation_id));
                                }else{
                                    lhs=lhs+Ti[problem.jobs.get(i).operations.get(0).get(0).operation_id];
                                }
                                if(problem.jobs.get(j).if_processed==1){
                                    c7.addTerm(-1,ti.get(problem.jobs.get(j).operations.get(0).get(0).operation_id));
                                }else{
                                    lhs=lhs-Ti[problem.jobs.get(j).operations.get(0).get(0).operation_id];
                                }
                                model.addConstr(c7, GRB.LESS_EQUAL,0-lhs,"c20:"+Integer.toString(i)+"_"+Integer.toString(j));
                            }
                        }
                    }

                }

            }
            //arranging start times will not work for clean jobs; therefore in terms of aik
            /*for(int i=0;i<problem.jobs.size()-1;i++){
                if(!problem.jobs.get(i).seq.equals("A") && !problem.jobs.get(i).seq.equals("B") ){
                    for(int j=i+1;j<problem.jobs.size();j++){
                        if(!problem.jobs.get(j).seq.equals("A") && !problem.jobs.get(j).seq.equals("B") ){
                            if(problem.jobs.get(i).seq.equals(problem.jobs.get(j).seq) && (problem.jobs.get(i).if_processed==1) && (problem.jobs.get(j).if_processed==1) ){
                                GRBLinExpr c7 = new GRBLinExpr();
                                for(int k =0;k<problem.machines.size();k++){
                                    c7.addTerm(1,aik.get(problem.jobs.get(i).operations.get(0).get(0).operation_id)[k]);
                                    c7.addTerm(-1,aik.get(problem.jobs.get(j).operations.get(0).get(0).operation_id)[k]);
                                }
                                model.addConstr(c7, GRB.GREATER_EQUAL,0,"c20:"+Integer.toString(i)+"_"+Integer.toString(j));
                            }
                        }
                    }
                }
            }*/

            //constraints 21: each seqA JOB has a position in la/lb and in lc/ld, SIMILARLY seqB job,chA, chB, chC, chD jobs
            /*for(Job j: problem.jobs){
                if(j.seq.equals("A") && j.if_processed==1){
                    GRBLinExpr c21ab = new GRBLinExpr();
                    GRBLinExpr c21cd = new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21ab.addTerm(1, la.get(j.job_id)[pos]);
                        c21ab.addTerm(1, lb.get(j.job_id)[pos]);

                        c21cd.addTerm(1, lc.get(j.job_id)[pos]);
                        c21cd.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21ab,GRB.EQUAL,1,"c21ab_jobA_"+Integer.toString(j.job_id));
                    model.addConstr(c21cd,GRB.EQUAL,1,"c21cd_jobA_"+Integer.toString(j.job_id));
                }

                if(j.seq.equals("B") && j.if_processed==1 ){
                    GRBLinExpr c21cd = new GRBLinExpr();
                    GRBLinExpr c21ab = new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){

                        c21ab.addTerm(1, la.get(j.job_id)[pos]);
                        c21ab.addTerm(1, lb.get(j.job_id)[pos]);

                        c21cd.addTerm(1, lc.get(j.job_id)[pos]);
                        c21cd.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21ab,GRB.EQUAL,0,"c21ab_jobB_"+Integer.toString(j.job_id));//no assignments in ch A and B
                    model.addConstr(c21cd,GRB.EQUAL,1,"c21cd_jobB_"+Integer.toString(j.job_id));
                }

                if(j.seq.equals("chA") && j.if_processed==1){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id)[pos]);
                        c21chB.addTerm(1, lb.get(j.job_id)[pos]);
                        c21chC.addTerm(1, lc.get(j.job_id)[pos]);
                        c21chD.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,1,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }

                if(j.seq.equals("chB") && j.if_processed==1){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id)[pos]);
                        c21chB.addTerm(1, lb.get(j.job_id)[pos]);
                        c21chC.addTerm(1, lc.get(j.job_id)[pos]);
                        c21chD.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,1,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }
                if(j.seq.equals("chC") && j.if_processed==1){//System.out.println("\nYESC");
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id)[pos]);
                        c21chB.addTerm(1, lb.get(j.job_id)[pos]);
                        c21chC.addTerm(1, lc.get(j.job_id)[pos]);
                        c21chD.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,1,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }
                if(j.seq.equals("chD") && j.if_processed==1 ){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id)[pos]);
                        c21chB.addTerm(1, lb.get(j.job_id)[pos]);
                        c21chC.addTerm(1, lc.get(j.job_id)[pos]);
                        c21chD.addTerm(1, ld.get(j.job_id)[pos]);
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,1,"c21chD_"+Integer.toString(j.job_id));
                }
            }

            //constraints 22: linking constraints la and aik
            for(Job job: problem.jobs){
                if(job.seq.equals("A") && job.if_processed==1){

                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    GRBLinExpr c22AB = new GRBLinExpr();//linking constraints lb and aik
                    GRBLinExpr c22AC = new GRBLinExpr();//linking constraints lc and aik
                    GRBLinExpr c22AD = new GRBLinExpr();//linking constraints ld and aik

                    double lhsa=0;
                    double lhsb=0;
                    double lhsc=0;
                    double lhsd=0;

                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,la.get(job.job_id)[pos]);
                        c22AB.addTerm(1,lb.get(job.job_id)[pos]);
                        c22AC.addTerm(1,lc.get(job.job_id)[pos]);
                        c22AD.addTerm(1,ld.get(job.job_id)[pos]);
                    }

                    if(job.if_processed==2){
                        lhsa-=Aik[job.operations.get(9).get(0).operation_id][6];
                        lhsb-=Aik[job.operations.get(9).get(0).operation_id][7];
                        lhsc-=Aik[job.operations.get(12).get(0).operation_id][8];
                        lhsd-=Aik[job.operations.get(12).get(0).operation_id][9];

                    }else{
                        c22AA.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id)[6]);
                        c22AB.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id)[7]);
                        c22AC.addTerm(-1,aik.get(job.operations.get(12).get(0).operation_id)[8]);
                        c22AD.addTerm(-1,aik.get(job.operations.get(12).get(0).operation_id)[9]);
                    }

                    model.addConstr(c22AA,GRB.EQUAL,0-lhsa,"c22AA_"+Integer.toString(job.job_id));
                    model.addConstr(c22AB,GRB.EQUAL,0-lhsb,"c22AB_"+Integer.toString(job.job_id));
                    model.addConstr(c22AC,GRB.EQUAL,0-lhsc,"c22AC_"+Integer.toString(job.job_id));
                    model.addConstr(c22AD,GRB.EQUAL,0-lhsd,"c22AD_"+Integer.toString(job.job_id));
                }

                if(job.seq.equals("B") && job.if_processed==1){

                    GRBLinExpr c22BC = new GRBLinExpr();//linking constraints lc and aik
                    GRBLinExpr c22BD = new GRBLinExpr();//linking constraints ld and aik
                    double lhsc=0;
                    double lhsd=0;

                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22BC.addTerm(1,lc.get(job.job_id)[pos]);
                        c22BD.addTerm(1,ld.get(job.job_id)[pos]);
                    }
                    if(job.if_processed==2){
                        lhsc-=Aik[job.operations.get(9).get(0).operation_id][8];
                        lhsd-=Aik[job.operations.get(9).get(0).operation_id][9];
                    }else{
                        c22BC.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id)[8]);
                        c22BD.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id)[9]);
                    }

                    model.addConstr(c22BC,GRB.EQUAL,0-lhsc,"c22BC_"+Integer.toString(job.job_id));
                    model.addConstr(c22BD,GRB.EQUAL,0-lhsd,"c22BD_"+Integer.toString(job.job_id));
                }
                if(job.seq.equals("chA") && job.if_processed==1){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    double lhs=0;
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,la.get(job.job_id)[pos]);
                    }
                    if(job.if_processed==2){
                        lhs-=Aik[job.operations.get(0).get(0).operation_id][6];
                    }else{
                        c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id)[6]);
                    }
                    model.addConstr(c22AA,GRB.EQUAL,0-lhs,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq.equals("chB") && job.if_processed==1){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    double lhs=0;
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,lb.get(job.job_id)[pos]);
                    }
                    if(job.if_processed==2){
                        lhs-=Aik[job.operations.get(0).get(0).operation_id][7];
                    }else{
                        c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id)[7]);
                    }
                    model.addConstr(c22AA,GRB.EQUAL,0-lhs,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq.equals("chC") && job.if_processed==1){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    double lhs=0;
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,lc.get(job.job_id)[pos]);
                    }
                    if(job.if_processed==2){
                        lhs-=Aik[job.operations.get(0).get(0).operation_id][8];
                    }else{
                        c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id)[8]);
                    }
                    model.addConstr(c22AA,GRB.EQUAL,0-lhs,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq.equals("chD") && job.if_processed==1){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    double lhs=0;
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,ld.get(job.job_id)[pos]);
                    }
                    if(job.if_processed==2){
                        lhs-=Aik[job.operations.get(0).get(0).operation_id][9];
                    }else{
                        c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id)[9]);
                    }
                    model.addConstr(c22AA,GRB.EQUAL,0-lhs,"c22AA_"+Integer.toString(job.job_id));
                }

            }

            //constraints 23: periodic cleaning of CH at multiples of the period and no cleaning assigned in other positions
            //chamber A, B
            for(int i=0;i<problem.jobs.size();i++){//no cleaning assigned in other positions
                if((i+1)%16!=0){
                    GRBLinExpr c23A = new GRBLinExpr();
                    GRBLinExpr c23B = new GRBLinExpr();
                    double lhsa=0;
                    double lhsb=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if(problem.jobs.get(j).seq.equals("chA")){
                            if(problem.jobs.get(j).if_processed==1){
                                c23A.addTerm(1,la.get(j)[i]);
                            }else{
                                lhsa=lhsa+La[j][i];
                            }

                        }
                        if(problem.jobs.get(j).seq.equals("chB")){
                            if(problem.jobs.get(j).if_processed==1){
                                c23B.addTerm(1,lb.get(j)[i]);
                            }else{
                                lhsb=lhsb+Lb[j][i];
                            }
                        }
                    }
                    model.addConstr(c23A, GRB.EQUAL,0-lhsa, "c23A");
                    model.addConstr(c23B, GRB.EQUAL,0-lhsb, "c23B");
                }
            }
            for(int i=1;i<problem.jobs.size()/16;i++){
                GRBLinExpr c23A = new GRBLinExpr();
                GRBLinExpr c23B = new GRBLinExpr();
                double lhsa=0;
                double lhsb=0;
                for(int j=0;j<problem.jobs.size();j++){
                    if(!problem.jobs.get(j).seq.equals("chA")){
                        if(problem.jobs.get(j).if_processed==1 ){
                            c23A.addTerm(1,la.get(j)[i*(16)-2]);
                        }else{
                            lhsa=lhsa+La[j][i*(16)-2];
                        }
                    }
                    if(!problem.jobs.get(j).seq.equals("chB")){
                        if(problem.jobs.get(j).if_processed==1 ){
                            c23B.addTerm(1,lb.get(j)[i*(16)-2]);
                        }else{
                            lhsb=lhsb+Lb[j][i*(16)-2];
                        }

                    }
                }
                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).seq.equals("chA")){
                        if(problem.jobs.get(j).if_processed==1){
                            c23A.addTerm(-1,la.get(j)[i*(16)-1]);
                        }else{
                            lhsa=lhsa-La[j][i*(16)-1];
                        }
                    }
                    if(problem.jobs.get(j).seq.equals("chB")){
                        if(problem.jobs.get(j).if_processed==1){
                            c23A.addTerm(-1,lb.get(j)[i*(16)-1]);
                        }else{
                            lhsb=lhsb-Lb[j][i*(16)-1];
                        }
                    }
                }
                model.addConstr(c23A, GRB.EQUAL,0-lhsa, "c23A");
                model.addConstr(c23B, GRB.EQUAL,0-lhsb, "c23B");
            }

            //chamber C,D
            for(int i=0;i<problem.jobs.size();i++){//no cleaning assigned in other positions
                if((i+1)%4!=0){
                    GRBLinExpr c23C = new GRBLinExpr();
                    GRBLinExpr c23D = new GRBLinExpr();
                    double lhsc=0;
                    double lhsd=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if(problem.jobs.get(j).seq.equals("chC")){
                            if(problem.jobs.get(j).if_processed==1){
                                c23C.addTerm(1,lc.get(j)[i]);
                            }else{
                                lhsc=lhsc+Lc[j][i];
                            }
                        }
                        if(problem.jobs.get(j).seq.equals("chD")){
                            if(problem.jobs.get(j).if_processed==1){
                                c23D.addTerm(1,ld.get(j)[i]);
                            }else{
                                lhsd=lhsd+Ld[j][i];
                            }
                        }
                    }
                    model.addConstr(c23C, GRB.EQUAL,0-lhsc, "c23C");
                    model.addConstr(c23D, GRB.EQUAL,0-lhsd, "c23D");
                }
            }
            for(int i=1;i<problem.jobs.size()/4;i++){
                GRBLinExpr c23C = new GRBLinExpr();
                GRBLinExpr c23D = new GRBLinExpr();
                double lhsc=0;
                double lhsd=0;
                for(int j=0;j<problem.jobs.size();j++){
                    if(!problem.jobs.get(j).seq.equals("chC")){
                        if(problem.jobs.get(j).if_processed==1 ){
                            c23C.addTerm(1,lc.get(j)[i*(4)-2]);
                        }else{
                            lhsc=lhsc+Lc[j][i*(4)-2];
                        }
                    }
                    if(!problem.jobs.get(j).seq.equals("chD")){
                        if(problem.jobs.get(j).if_processed==1){
                            c23D.addTerm(1,ld.get(j)[i*(4)-2]);
                        }else{
                            lhsd=lhsd+Ld[j][i*(4)-2];
                        }
                    }
                }
                for(int j=0;j<problem.jobs.size();j++){
                    //System.out.print("\nJ: "+j);
                    if(problem.jobs.get(j).seq.equals("chC")){
                        if(problem.jobs.get(j).if_processed==1){
                            c23C.addTerm(-1,lc.get(j)[i*(4)-1]);
                        }else{
                            lhsc=lhsc-Lc[j][i*(4)-1];
                        }

                    }
                    if(problem.jobs.get(j).seq.equals("chD")){
                        if(problem.jobs.get(j).if_processed==1){
                            c23D.addTerm(-1,ld.get(j)[i*(4)-1]);
                        }else{
                            lhsd=lhsd-Ld[j][i*(4)-1];
                        }
                    }
                }
                model.addConstr(c23C, GRB.EQUAL,0-lhsc, "c23C");
                model.addConstr(c23D, GRB.EQUAL,0-lhsd, "c23D");
            }

            //constraints 24: label implementation
            for (int[] ij: bij.keySet()){
                Operation i=problem.operations.get(ij[0]);
                Operation j=problem.operations.get(ij[1]);
                if(problem.processes.get(i.process_id).process_name.equals("CHAB process") && problem.processes.get(j.process_id).seq.equals("CHAB process") && ij[0]!=ij[1]){
                    GRBLinExpr c24A = new GRBLinExpr();//for CHA
                    GRBLinExpr c24B = new GRBLinExpr();//for CHA
                    double lhsa=0;
                    double lhsb=0;

                    for(int pos=0;pos<problem.jobs.size();pos++) {
                        c24A.addTerm(pos, la.get(i.job_id)[pos]);
                        c24A.addTerm(-pos, la.get(j.job_id)[pos]);

                        c24B.addTerm(pos, lb.get(i.job_id)[pos]);
                        c24B.addTerm(-pos, lb.get(j.job_id)[pos]);
                    }
                    if(problem.jobs.get(i.job_id).if_processed==2){
                        lhsa+=M*Aik[i.operation_id][6];
                        lhsb+=M*Aik[i.operation_id][7];
                    }else{
                        c24A.addTerm(M,aik.get(i.operation_id)[6]);
                        c24B.addTerm(M,aik.get(i.operation_id)[7]);
                    }

                    c24A.addTerm(M,aik.get(j.operation_id)[6]);
                    c24A.addTerm(M,bij.get(ij));
                    model.addConstr(c24A,GRB.LESS_EQUAL,(3*M-1)-lhsa, "C24A");


                    c24B.addTerm(M,aik.get(j.operation_id)[7]);
                    c24B.addTerm(M,bij.get(ij));
                    model.addConstr(c24B,GRB.LESS_EQUAL,(3*M-1)-lhsb, "C24B");

                }
            }

            for (int[] ij: bij.keySet()){
                Operation i=problem.operations.get(ij[0]);
                Operation j=problem.operations.get(ij[1]);
                if(problem.processes.get(i.process_id).process_name.equals("CHCD process") && problem.processes.get(j.process_id).seq.equals("CHCD process") && ij[0]!=ij[1]){
                    GRBLinExpr c24C = new GRBLinExpr();//for CHA
                    GRBLinExpr c24D = new GRBLinExpr();//for CHA
                    double lhsc=0;
                    double lhsd=0;

                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c24C.addTerm(pos, lc.get(i.job_id)[pos]);
                        c24C.addTerm(-pos, la.get(j.job_id)[pos]);

                        c24D.addTerm(pos, ld.get(i.job_id)[pos]);
                        c24D.addTerm(-pos, lb.get(j.job_id)[pos]);
                    }
                    if(problem.jobs.get(i.job_id).if_processed==2){
                        lhsc+=M*Aik[i.operation_id][8];
                        lhsd+=M*Aik[i.operation_id][9];
                    }else{
                        c24C.addTerm(M,aik.get(i.operation_id)[8]);
                        c24D.addTerm(M,aik.get(i.operation_id)[9]);
                    }

                    c24C.addTerm(M,aik.get(j.operation_id)[8]);
                    c24C.addTerm(M,bij.get(ij));
                    model.addConstr(c24C,GRB.LESS_EQUAL,(3*M-1)-lhsc, "C24C");

                    c24D.addTerm(M,aik.get(j.operation_id)[9]);
                    c24D.addTerm(M,bij.get(ij));
                    model.addConstr(c24D,GRB.LESS_EQUAL,(3*M-1)-lhsd, "C24D");
                }
            }

            //constraints 25: symmetry breaking and arrangement of labels
            for(int pos=0;pos<problem.jobs.size()-1;pos++){
                GRBLinExpr c25A = new GRBLinExpr();
                GRBLinExpr c25B = new GRBLinExpr();
                GRBLinExpr c25C = new GRBLinExpr();
                GRBLinExpr c25D = new GRBLinExpr();

                double lhsa=0;
                double lhsb=0;
                double lhsc=0;
                double lhsd=0;

                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).if_processed==1){

                        c25A.addTerm(1, la.get(j)[pos]);
                        c25A.addTerm(-1, la.get(j)[pos+1]);

                        c25B.addTerm(1, lb.get(j)[pos]);
                        c25B.addTerm(-1, lb.get(j)[pos+1]);

                        c25C.addTerm(1, lc.get(j)[pos]);
                        c25C.addTerm(-1, lc.get(j)[pos+1]);

                        c25D.addTerm(1, ld.get(j)[pos]);
                        c25D.addTerm(-1, ld.get(j)[pos+1]);
                    }else{
                        lhsa+=La[j][pos];
                        lhsa=lhsa-La[j][pos+1];

                        lhsb+=Lb[j][pos];
                        lhsb=lhsb-Lb[j][pos+1];

                        lhsc+=Lc[j][pos];
                        lhsc=lhsc-Lc[j][pos+1];

                        lhsd+=Ld[j][pos];
                        lhsd=lhsd-Ld[j][pos+1];
                    }
                }
                model.addConstr(c25A,GRB.GREATER_EQUAL,0-lhsa,"C25A");
                model.addConstr(c25B,GRB.GREATER_EQUAL,0-lhsb,"C25B");
                model.addConstr(c25C,GRB.GREATER_EQUAL,0-lhsc,"C25C");
                model.addConstr(c25D,GRB.GREATER_EQUAL,0-lhsd,"C25D");
            }

            //constraints 26: each position can have at most one job
            for(int pos=0;pos<problem.jobs.size();pos++){
                GRBLinExpr c26A = new GRBLinExpr();
                GRBLinExpr c26B = new GRBLinExpr();
                GRBLinExpr c26C = new GRBLinExpr();
                GRBLinExpr c26D = new GRBLinExpr();

                double lhsa=0;
                double lhsb=0;
                double lhsc=0;
                double lhsd=0;

                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).if_processed==1){
                        c26A.addTerm(1, la.get(j)[pos]);
                        c26B.addTerm(1, lb.get(j)[pos]);
                        c26C.addTerm(1, lc.get(j)[pos]);
                        c26D.addTerm(1, ld.get(j)[pos]);
                    }else{
                        lhsa+=La[j][pos];
                        lhsb+=Lb[j][pos];
                        lhsc+=Lc[j][pos];
                        lhsd+=Ld[j][pos];
                    }

                }
                model.addConstr(c26A,GRB.LESS_EQUAL,1-lhsa,"C25A");
                model.addConstr(c26B,GRB.LESS_EQUAL,1-lhsb,"C25B");
                model.addConstr(c26C,GRB.LESS_EQUAL,1-lhsc,"C25C");
                model.addConstr(c26D,GRB.LESS_EQUAL,1-lhsd,"C25D");
            }

            //constraints 27: link time labels and labels
            for(int pos=0;pos<problem.jobs.size()-1;pos++){
                for(Operation i: problem.operations){
                    for(Operation j: problem.operations){
                        if(i!=j && i.job_id<problem.jobs.size() && j.job_id<problem.jobs.size()){
                            if(problem.jobs.get(i.job_id).if_processed!=0 && problem.jobs.get(j.job_id).if_processed!=0){
                                if(problem.processes.get(i.process_id).eligible_machines.contains(6) && problem.processes.get(j.process_id).eligible_machines.contains(6)){
                                    GRBLinExpr c27A = new GRBLinExpr();
                                    double lhsa=0;

                                    int found=0;
                                    if(problem.operations.get(i.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(i.job_id).if_processed==2){
                                            lhsa=lhsa+Ti[i.operation_id];
                                            lhsa=lhsa+H*La[i.job_id][pos];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27A.addTerm(1, ti.get(i.operation_id));
                                        c27A.addTerm(H, la.get(i.job_id)[pos]);
                                    }

                                    found=0;
                                    if(problem.operations.get(j.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(j.job_id).if_processed==2){
                                            lhsa=lhsa-Ti[j.operation_id];
                                            lhsa=lhsa+H*La[j.job_id][pos+1];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27A.addTerm(-1, ti.get(j.operation_id));
                                        c27A.addTerm(H, la.get(j.job_id)[pos+1]);
                                    }

                                    int index=0;
                                    for(int k:problem.processes.get(i.process_id).eligible_machines){
                                        if(k==6){
                                            break;
                                        }index++;
                                    }
                                    model.addConstr(c27A, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index))-lhsa, "C27A");
                                }

                                if(problem.processes.get(i.process_id).eligible_machines.contains(7) && problem.processes.get(j.process_id).eligible_machines.contains(7)){
                                    GRBLinExpr c27B = new GRBLinExpr();
                                    double lhsa=0;
                                    int found=0;
                                    if(problem.operations.get(i.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(i.job_id).if_processed==2){
                                            lhsa=lhsa+Ti[i.operation_id];
                                            lhsa=lhsa+H*Lb[i.job_id][pos];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27B.addTerm(1, ti.get(i.operation_id));
                                        c27B.addTerm(H, lb.get(i.job_id)[pos]);
                                    }

                                    found=0;
                                    if(problem.operations.get(j.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(j.job_id).if_processed==2){
                                            lhsa=lhsa-Ti[j.operation_id];
                                            lhsa=lhsa+H*Lb[j.job_id][pos+1];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27B.addTerm(-1, ti.get(j.operation_id));
                                        c27B.addTerm(H, lb.get(j.job_id)[pos+1]);
                                    }

                                    int index=0;
                                    for(int k:problem.processes.get(i.process_id).eligible_machines){
                                        if(k==7){
                                            break;
                                        }index++;
                                    }
                                    model.addConstr(c27B, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index))-lhsa, "C27B");
                                }

                                if(problem.processes.get(i.process_id).eligible_machines.contains(8) && problem.processes.get(j.process_id).eligible_machines.contains(8)){
                                    GRBLinExpr c27C = new GRBLinExpr();
                                    double lhsa=0;

                                    int found=0;
                                    if(problem.operations.get(i.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(i.job_id).if_processed==2){
                                            lhsa=lhsa+Ti[i.operation_id];
                                            lhsa=lhsa+H*Lc[i.job_id][pos];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27C.addTerm(1, ti.get(i.operation_id));
                                        c27C.addTerm(H, lc.get(i.job_id)[pos]);
                                    }

                                    found=0;
                                    if(problem.operations.get(j.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(j.job_id).if_processed==2){
                                            lhsa=lhsa-Ti[j.operation_id];
                                            lhsa=lhsa+H*Lc[j.job_id][pos+1];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27C.addTerm(-1, ti.get(j.operation_id));
                                        c27C.addTerm(H, lc.get(j.job_id)[pos+1]);
                                    }

                                    int index=0;
                                    for(int k:problem.processes.get(i.process_id).eligible_machines){
                                        if(k==8){
                                            break;
                                        }index++;
                                    }
                                    model.addConstr(c27C, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index))-lhsa, "C27C");
                                }

                                if(problem.processes.get(i.process_id).eligible_machines.contains(9) && problem.processes.get(j.process_id).eligible_machines.contains(9)){
                                    GRBLinExpr c27D = new GRBLinExpr();
                                    double lhsa=0;

                                    int found=0;
                                    if(problem.operations.get(i.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(i.job_id).if_processed==2){
                                            lhsa=lhsa+Ti[i.operation_id];
                                            lhsa=lhsa+H*Ld[i.job_id][pos];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27D.addTerm(1, ti.get(i.operation_id));
                                        c27D.addTerm(H, ld.get(i.job_id)[pos]);
                                    }

                                    found=0;
                                    if(problem.operations.get(j.operation_id).job_id<problem.jobs.size()){
                                        if(problem.jobs.get(j.job_id).if_processed==2){
                                            lhsa=lhsa-Ti[j.operation_id];
                                            lhsa=lhsa+H*Ld[j.job_id][pos+1];
                                            found=1;
                                        }
                                    }
                                    if(found==0){
                                        c27D.addTerm(-1, ti.get(j.operation_id));
                                        c27D.addTerm(H, ld.get(j.job_id)[pos+1]);
                                    }

                                    int index=0;
                                    for(int k:problem.processes.get(i.process_id).eligible_machines){
                                        if(k==9){
                                            break;
                                        }index++;
                                    }
                                    model.addConstr(c27D, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index))-lhsa, "C27D");
                                }
                            }

                        }
                    }
                }
            }
            System.out.println("\nLabel  constrs added" + System.nanoTime()/1000000000.0);

            //constraints 28: assign a sequence clean whenever A succeeds B
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(i!=j && i.job_id<problem.jobs.size() && j.job_id<problem.jobs.size()) {

                        if (problem.jobs.get(i.job_id).if_processed == 2 && problem.jobs.get(j.job_id).if_processed == 2 && Bij[i.operation_id][j.operation_id] == 0) {
                            //System.out.println(problem.operations.get(i.operation_id).job_id+"_"+problem.operations.get(j.operation_id).job_id);
                            continue;
                        }

                        Process p1 = problem.processes.get(i.process_id);
                        Process p2 = problem.processes.get(j.process_id);

                        if (p1.seq.equals("B") && p2.seq.equals("A") && ((p1.process_name.equals("CHAB process") && p2.process_name.equals("CHAB process")) || (p1.process_name.equals("CHCD process")) && p2.process_name.equals("CHCD process"))) {

                            List<GRBVar> dell_s= new ArrayList<GRBVar>();
                            int [] bij_key = new int[2];

                            int s_len=-1;
                            GRBLinExpr c28s = new GRBLinExpr();
                            int Found=0;

                            for(Operation s: problem.operations){
                                if(s.job_id>=(problem.jobs.size())){

                                    int found=0; int found1=0; int found2=0;
                                    GRBVar ds= model.addVar(0,1,1,GRB.BINARY,"s_"+Integer.toString(s.operation_id));
                                    dell_s.add(ds);
                                    s_len++;

                                    GRBLinExpr c28 = new GRBLinExpr();
                                    GRBLinExpr c28a = new GRBLinExpr();
                                    double lhs=0;

                                    for (int[] ij : bij.keySet()) {
                                        if (ij[0] == i.operation_id && ij[1] == j.operation_id && found == 0) {
                                            bij_key=ij;
                                            c28.addTerm(1, bij.get(ij));
                                            c28a.addTerm(-1, bij.get(ij));

                                            GRBLinExpr c28e = new GRBLinExpr();
                                            c28e.addTerm(-1,bij.get(ij));
                                            c28e.addTerm(1,dell_s.get(s_len));
                                            model.addConstr(c28e, GRB.LESS_EQUAL,0,"c28e");

                                            found = 1;
                                            Found=1;
                                        }
                                        if (ij[0] == i.operation_id && ij[1] == s.operation_id && found1 == 0) {
                                            c28.addTerm(1, bij.get(ij));
                                            c28a.addTerm(-1, bij.get(ij));

                                            GRBLinExpr c28e = new GRBLinExpr();
                                            c28e.addTerm(-1,bij.get(ij));
                                            c28e.addTerm(1,dell_s.get(s_len));
                                            model.addConstr(c28e, GRB.LESS_EQUAL,0,"c28e");

                                            found1 = 1;
                                        }
                                        if (ij[0] == s.operation_id && ij[1] == j.operation_id && found2 == 0) {
                                            c28.addTerm(1, bij.get(ij));
                                            c28a.addTerm(-1, bij.get(ij));

                                            GRBLinExpr c28e = new GRBLinExpr();
                                            c28e.addTerm(-1,bij.get(ij));
                                            c28e.addTerm(1,dell_s.get(s_len));
                                            model.addConstr(c28e, GRB.LESS_EQUAL,0,"c28e");

                                            found2 = 1;
                                        }
                                        if (found == 1 && found2 == 1 && found1==1) {
                                            break;
                                        }
                                    }
                                    if (found == 0) {
                                        lhs = lhs + Bij[i.operation_id][j.operation_id];

                                        GRBLinExpr c28e = new GRBLinExpr();
                                        c28e.addTerm(1,dell_s.get(s_len));
                                        model.addConstr(c28e, GRB.LESS_EQUAL,Bij[i.operation_id][j.operation_id],"c28e");

                                    }
                                    if (found1 == 0) {
                                        lhs = lhs + Bij[i.operation_id][s.operation_id];

                                        GRBLinExpr c28e = new GRBLinExpr();
                                        c28e.addTerm(1,dell_s.get(s_len));
                                        model.addConstr(c28e, GRB.LESS_EQUAL,Bij[i.operation_id][s.operation_id],"c28e");
                                    }
                                    if (found2 == 0) {
                                        lhs = lhs + Bij[s.operation_id][j.operation_id];

                                        GRBLinExpr c28e = new GRBLinExpr();
                                        c28e.addTerm(1,dell_s.get(s_len));
                                        model.addConstr(c28e, GRB.LESS_EQUAL,Bij[s.operation_id][j.operation_id],"c28e");
                                    }

                                    c28.addTerm(-3,dell_s.get(s_len));
                                    c28a.addTerm(3,dell_s.get(s_len));
                                    model.addConstr(c28,GRB.LESS_EQUAL,1-lhs,"c28");
                                    model.addConstr(c28a,GRB.LESS_EQUAL,0+lhs,"c28a");

                                    c28s.addTerm(-1,dell_s.get(s_len));
                                }
                            }
                            if(Found==1){
                                c28s.addTerm(2,bij.get(bij_key));//big M is set as 2
                                model.addConstr(c28s,GRB.LESS_EQUAL,1,"c28s");
                            }else{
                                model.addConstr(c28s,GRB.LESS_EQUAL,(1-2*Bij[i.operation_id][j.operation_id]),"c28s");
                            }

                        }
                    }
                }
            }
            /*for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(i!=j){
                        if(i.job_id<problem.jobs.size() && j.job_id<problem.jobs.size()){
                            if(problem.jobs.get(i.job_id).if_processed==2 && problem.jobs.get(j.job_id).if_processed==2 && Bij[i.operation_id][j.operation_id]==0){
                                //System.out.println(problem.operations.get(i.operation_id).job_id+"_"+problem.operations.get(j.operation_id).job_id);
                                continue;
                            }
                        }
                        Process p1=problem.processes.get(i.process_id);
                        Process p2=problem.processes.get(j.process_id);


                        if(p1.seq.equals("B") && p2.seq.equals("A") && ((p1.process_name.equals("CHAB process") && p2.process_name.equals("CHAB process"))|| (p1.process_name.equals("CHCD process")) && p2.process_name.equals("CHCD process")) ){
                            GRBLinExpr c28D = new GRBLinExpr();
                            GRBLinExpr c28Da = new GRBLinExpr();
                            //System.out.println("\nYESYESYES");

                            double lhs=0;
                            double lhsa=0;
                            double lhsS=0;

                            int found=0;
                            for(int []ij: bij.keySet()){
                                if(ij[0]==i.operation_id && ij[1]==j.operation_id){
                                    c28D.addTerm(1,bij.get(ij));
                                    c28Da.addTerm(1,bij.get(ij));
                                    found=1;break;
                                }
                            }
                            if(found==0){
                                lhs+=Bij[i.operation_id][j.operation_id];
                                lhsa+=Bij[i.operation_id][j.operation_id];
                            }

                            for(Operation s: problem.operations){
                                if(s.job_id>=(problem.jobs.size())){
                                    //System.out.println("\nYESYESYES");
                                    found=0;
                                    for(int []ij: bij.keySet()){
                                        if(ij[0]==i.operation_id && ij[1]==s.operation_id){
                                            c28D.addTerm(-1,bij.get(ij));
                                            found=1;break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs-Bij[i.operation_id][s.operation_id];
                                    }

                                    found=0;
                                    for(int []ij: bij.keySet()){
                                        if(ij[0]==s.operation_id && ij[1]==j.operation_id){
                                            c28Da.addTerm(-1,bij.get(ij));
                                            found=1;break;
                                        }
                                    }
                                    if(found==0){
                                        lhsa=lhsa-Bij[s.operation_id][j.operation_id];
                                    }
                                }
                            }
                            model.addConstr(c28D,GRB.LESS_EQUAL,0-lhs,"c28D_"+problem.operations.get(i.operation_id).job_id+"_"+problem.operations.get(j.operation_id).job_id);
                            model.addConstr(c28Da,GRB.LESS_EQUAL,0-lhsa,"c28Da_"+problem.operations.get(i.operation_id).job_id+"_"+problem.operations.get(j.operation_id).job_id);
                            //System.out.println(problem.operations.get(i.operation_id).job_id+"_"+problem.operations.get(j.operation_id).job_id);
                        }
                    }
                }
            }*/
            System.out.println("\nseqClean constrs added" + System.nanoTime()/1000000000.0);

            //constraints 28S: to ensure the s selected between operations i and j is the same (DOESNT EXCATLY DO IT - workaround - try)
            /*for(Operation s: problem.operations) {
                if(s.job_id>=problem.jobs.size()) {
                    for(Operation i: problem.operations){
                        if(i.job_id<problem.jobs.size()){
                            GRBLinExpr c28S = new GRBLinExpr();
                            GRBLinExpr c28S2 = new GRBLinExpr();
                            double lhs=0;
                            double lhs2=0;

                            int found=0; int found2=0;
                            for(int []ij: bij.keySet()){
                                if(ij[0]==i.operation_id && ij[1]==s.operation_id && found==0){
                                    c28S.addTerm(1,bij.get(ij));
                                    found=1;
                                }
                                if(ij[0]==s.operation_id && ij[1]==i.operation_id && found2==0){
                                    c28S2.addTerm(1,bij.get(ij));
                                    found2=1;
                                }
                                if(found==1 && found2==1){
                                    break;
                                }
                            }
                            if(found ==0){
                                lhs=lhs+Bij[i.operation_id][s.operation_id];
                            }
                            if(found2 ==0){
                                lhs=lhs2+Bij[s.operation_id][i.operation_id];
                            }

                            for(Operation j: problem.operations) {
                                if (j.job_id < problem.jobs.size() && j.operation_id != i.operation_id) {
                                    found = 0;
                                    found2 = 0;
                                    for (int[] ij : bij.keySet()) {
                                        if (ij[0] == s.operation_id && ij[1] == j.operation_id && found == 0) {
                                            c28S.addTerm(-1, bij.get(ij));
                                            found = 1;
                                        }
                                        if (ij[0] == j.operation_id && ij[1] == s.operation_id && found2 == 0) {
                                            c28S2.addTerm(-1, bij.get(ij));
                                            found2 = 1;
                                        }
                                        if (found == 1 && found2 == 1) {
                                            break;
                                        }
                                    }
                                    if (found == 0) {
                                        lhs = lhs - Bij[s.operation_id][j.operation_id];
                                    }
                                    if (found2 == 0) {
                                        lhs = lhs2 - Bij[j.operation_id][s.operation_id];
                                    }
                                }
                            }
                            model.addConstr(c28S,GRB.LESS_EQUAL,0-lhs,"c28S");
                            model.addConstr(c28S2,GRB.LESS_EQUAL,0-lhs2,"c28S2");
                        }
                    }
                }
            }*/

            System.out.println("\nConnecting s in seq clean constrs added" + System.nanoTime()/1000000000.0);

            //Cosntraints 29: link bij and aik variables
            for(Operation i: problem.operations){
                for(Operation s: problem.operations) {
                    Process p1 = problem.processes.get(i.process_id);
                    Process p2 = problem.processes.get(s.process_id);
                    if (p1.seq.equals("B") && s.job_id > (problem.jobs.size()) && (p1.process_name.equals("CHAB process") || p1.process_name.equals("CHCD process"))) {
                        GRBLinExpr c29 = new GRBLinExpr();
                        double lhs=0;
                        int found =0;
                        for(int []ij: bij.keySet()){
                            if(ij[0]==i.operation_id && ij[1]==s.operation_id){
                                c29.addTerm(1, bij.get(ij));
                                found=1;break;
                            }
                        }
                        if(found==0){
                            lhs=lhs+Bij[i.operation_id][s.operation_id];
                        }
                        found =0;
                        for(Integer o: aik.keySet()){
                            if(o==s.operation_id){
                                for (int k : p2.eligible_machines) {
                                    c29.addTerm(-1, aik.get(s.operation_id)[k]);
                                }
                                found =1;
                                break;
                            }
                        }
                        if(found==0){
                            for (int k : p2.eligible_machines) {
                                lhs=lhs-Aik[s.operation_id][k];
                            }
                        }
                        model.addConstr(c29, GRB.LESS_EQUAL, 0-lhs, "c29a");
                    }
                }
            }

            for(Operation s: problem.operations){
                for(Operation j: problem.operations) {
                    Process p1 = problem.processes.get(s.process_id);
                    Process p2 = problem.processes.get(j.process_id);
                    if (p2.seq.equals("A") && s.job_id > (problem.jobs.size()) && (p2.process_name.equals("CHAB process") || p2.process_name.equals("CHCD process"))) {
                        GRBLinExpr c29 = new GRBLinExpr();
                        double lhs=0;
                        int found =0;
                        for(int []ij: bij.keySet()){
                            if(ij[0]==s.operation_id && ij[1]==j.operation_id){
                                c29.addTerm(1, bij.get(ij));
                                found=1;break;
                            }
                        }
                        if(found==0){
                            lhs=lhs+Bij[s.operation_id][j.operation_id];
                        }
                        found =0;
                        for(Integer o: aik.keySet()){
                            if(o==s.operation_id){
                                for (int k : p1.eligible_machines) {
                                    c29.addTerm(-1, aik.get(s.operation_id)[k]);
                                }
                                found =1;
                                break;
                            }
                        }
                        if(found==0){
                            for (int k : p1.eligible_machines) {
                                lhs=lhs-Aik[s.operation_id][k];
                            }
                        }
                        model.addConstr(c29, GRB.LESS_EQUAL, 0-lhs, "c29b");
                    }
                }
            }

            //constraints 30: link bij and aik variables, the machine in which the seq clean is implemented must be the same
            for(Operation i: problem.operations){
                for(Operation s: problem.operations) {
                    Process p1 = problem.processes.get(i.process_id);
                    Process p2 = problem.processes.get(s.process_id);
                    if (p1.seq.equals("B") && s.job_id > (problem.jobs.size()) && (p1.process_name.equals("CHAB process") || p1.process_name.equals("CHCD process"))) {


                        for (int k : p2.eligible_machines) {
                            for(int kk : p1.eligible_machines){
                                if(k==kk){
                                    GRBLinExpr c30 = new GRBLinExpr();
                                    GRBLinExpr c30a = new GRBLinExpr();

                                    double lhs=0;
                                    double lhsa=0;

                                    int found =0;
                                    for(Integer o: aik.keySet()){
                                        if(o==i.operation_id){
                                            c30.addTerm(1, aik.get(i.operation_id)[k]);
                                            c30a.addTerm(-1, aik.get(i.operation_id)[k]);
                                            found =1;
                                            break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs+Aik[i.operation_id][k];
                                        lhsa=lhsa-Aik[i.operation_id][k];
                                    }

                                    found =0;
                                    for(Integer o: aik.keySet()){
                                        if(o==s.operation_id){
                                            c30.addTerm(-1, aik.get(s.operation_id)[k]);
                                            c30a.addTerm(1, aik.get(s.operation_id)[k]);
                                            found =1;
                                            break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs-Aik[s.operation_id][k];
                                        lhsa=lhsa+Aik[s.operation_id][k];
                                    }

                                    found =0;
                                    for(int []ij: bij.keySet()){
                                        if(ij[0]==i.operation_id && ij[1]==s.operation_id){
                                            c30.addTerm(M, bij.get(ij));
                                            c30a.addTerm(M, bij.get(ij));
                                            found=1;break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs+M*Bij[i.operation_id][s.operation_id];
                                        lhsa=lhsa+M*Bij[i.operation_id][s.operation_id];
                                    }
                                    model.addConstr(c30, GRB.LESS_EQUAL, M-lhs, "c30");
                                    model.addConstr(c30a, GRB.LESS_EQUAL, M-lhsa, "c30a");
                                    break;
                                }
                            }

                        }
                    }
                }
            }

            for(Operation s: problem.operations){
                for(Operation i: problem.operations) {
                    Process p1 = problem.processes.get(s.process_id);
                    Process p2 = problem.processes.get(i.process_id);
                    if (p2.seq.equals("A") && s.job_id > (problem.jobs.size()) && (p2.process_name.equals("CHAB process") || p2.process_name.equals("CHCD process"))) {

                        for (int k : p1.eligible_machines) {
                            for(int kk : p2.eligible_machines){
                                if(k==kk){
                                    GRBLinExpr c30 = new GRBLinExpr();
                                    GRBLinExpr c30a = new GRBLinExpr();
                                    double lhs=0;
                                    double lhsa=0;

                                    int found =0;
                                    for(Integer o: aik.keySet()){
                                        if(o==s.operation_id){
                                            c30.addTerm(1, aik.get(s.operation_id)[k]);
                                            c30a.addTerm(-1, aik.get(s.operation_id)[k]);
                                            found =1;
                                            break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs+Aik[s.operation_id][k];
                                        lhsa=lhsa-Aik[s.operation_id][k];
                                    }

                                    found =0;
                                    for(Integer o: aik.keySet()){
                                        if(o==i.operation_id){
                                            c30.addTerm(-1, aik.get(i.operation_id)[k]);
                                            c30a.addTerm(1, aik.get(i.operation_id)[k]);
                                            found =1;
                                            break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs-Aik[i.operation_id][k];
                                        lhsa=lhsa+Aik[i.operation_id][k];
                                    }

                                    found =0;
                                    for(int []ij: bij.keySet()){
                                        if(ij[0]==s.operation_id && ij[1]==i.operation_id){
                                            c30.addTerm(M, bij.get(ij));
                                            c30a.addTerm(M, bij.get(ij));
                                            found=1;break;
                                        }
                                    }
                                    if(found==0){
                                        lhs=lhs+M*Bij[s.operation_id][i.operation_id];
                                        lhsa=lhsa+M*Bij[s.operation_id][i.operation_id];
                                    }
                                    model.addConstr(c30, GRB.LESS_EQUAL, M-lhs, "c30");
                                    model.addConstr(c30a, GRB.LESS_EQUAL, M-lhsa, "c30a");
                                }
                            }
                        }
                    }
                }
            }

            //constraints that tie certain operations

            for(Job j: problem.jobs) {//for all jobs
                if (j.seq.equals("A") && j.if_processed == 1) {

                    //constraints 31: end time of get from cass = start time of put to aligner
                    GRBLinExpr c31 = new GRBLinExpr();
                    c31.addTerm(1, ti.get(j.operations.get(0).get(0).operation_id));
                    c31.addTerm(-1, ti.get(j.operations.get(1).get(0).operation_id));
                    model.addConstr(c31, GRB.EQUAL, -problem.processes.get(j.operations.get(0).get(0).process_id).processing_times.get(0),"c31");

                    //constraints 32: end time of get from aligner = start time of put of LL; can be LLA or LLB --> disjunctions
                    //if put into LLA
                    GRBLinExpr c32 = new GRBLinExpr();
                    c32.addTerm(1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(0).operation_id)[0]);
                    c32.addTerm(-1,ti.get(j.operations.get(5).get(0).operation_id));
                    double lhs=H-problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32");

                    c32 = new GRBLinExpr();
                    c32.addTerm(1,ti.get(j.operations.get(5).get(0).operation_id));
                    c32.addTerm(-1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(0).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32a");

                    //if put into LLB
                    c32 = new GRBLinExpr();
                    c32.addTerm(1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(1).operation_id)[0]);
                    c32.addTerm(-1,ti.get(j.operations.get(5).get(1).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32b");

                    c32 = new GRBLinExpr();
                    c32.addTerm(1,ti.get(j.operations.get(5).get(1).operation_id));
                    c32.addTerm(-1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(1).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32b1");

                    //constraints 33: end time of get from LLA/LLB = start time of put to cass A in the end
                    //if get from LLA
                    GRBLinExpr c33 = new GRBLinExpr();
                    c33.addTerm(1, ti.get(j.operations.get(17).get(0).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(17).get(0).operation_id)[0]);
                    c33.addTerm(-1,ti.get(j.operations.get(18).get(0).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(17).get(0).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33");

                    c33 = new GRBLinExpr();
                    c33.addTerm(1,ti.get(j.operations.get(18).get(0).operation_id));
                    c33.addTerm(-1, ti.get(j.operations.get(17).get(0).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(17).get(0).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(17).get(0).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33a");

                    //if get from LLB
                    c33 = new GRBLinExpr();
                    c33.addTerm(1, ti.get(j.operations.get(17).get(1).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(17).get(1).operation_id)[0]);
                    c33.addTerm(-1,ti.get(j.operations.get(18).get(0).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(17).get(1).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33b");

                    c33 = new GRBLinExpr();
                    c33.addTerm(1,ti.get(j.operations.get(18).get(0).operation_id));
                    c33.addTerm(-1, ti.get(j.operations.get(17).get(1).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(17).get(1).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(17).get(1).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33b1");

                    //constraints 34: end time of get from LLA/LLB = start time of put to CHA/CHB
                    //if get from LLA and put to CHA
                    GRBLinExpr c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLA and put to CHB
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLB and put to CHA
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLB and put to CHB
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");


                    //constraints 35: end time of get from CHA/CHB = start time of put to CHC/CHD
                    //if get from CHA to CHC
                    GRBLinExpr c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(11).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(11).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHA to CHD
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(11).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(11).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHB to CHC
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(11).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(11).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHB to CHD
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(11).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(11).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(11).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //constraints 36: from CHC/CHD to LLA/LLB
                    //from CHC to LLA
                    GRBLinExpr c36 = new GRBLinExpr();
                    c36.addTerm(1,ti.get(j.operations.get(13).get(0).operation_id));
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(-1,ti.get(j.operations.get(15).get(0).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    c36 = new GRBLinExpr();
                    c36.addTerm(-1,ti.get(j.operations.get(13).get(0).operation_id));
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(+1,ti.get(j.operations.get(15).get(0).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    //if get from CHC to LLB
                    c36 = new GRBLinExpr();
                    c36.addTerm(1,ti.get(j.operations.get(13).get(0).operation_id));
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(-1,ti.get(j.operations.get(15).get(1).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    c36 = new GRBLinExpr();
                    c36.addTerm(-1,ti.get(j.operations.get(13).get(0).operation_id));
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(+1,ti.get(j.operations.get(15).get(1).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(0).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    //if get from CHD to LLA
                    c36 = new GRBLinExpr();
                    c36.addTerm(1,ti.get(j.operations.get(13).get(1).operation_id));
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(-1,ti.get(j.operations.get(15).get(0).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    c36 = new GRBLinExpr();
                    c36.addTerm(-1,ti.get(j.operations.get(13).get(1).operation_id));
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(+1,ti.get(j.operations.get(15).get(0).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(0).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    //if get from CHB to CHD
                    c36 = new GRBLinExpr();
                    c36.addTerm(1,ti.get(j.operations.get(13).get(1).operation_id));
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(-1,ti.get(j.operations.get(15).get(1).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");

                    c36 = new GRBLinExpr();
                    c36.addTerm(-1,ti.get(j.operations.get(13).get(1).operation_id));
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(-problem.processes.get(j.operations.get(13).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(+1,ti.get(j.operations.get(15).get(1).operation_id));
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[4]);
                    c36.addTerm(H,aik.get(j.operations.get(13).get(1).operation_id)[5]);
                    c36.addTerm(H,aik.get(j.operations.get(15).get(1).operation_id)[5]);
                    model.addConstr(c36,GRB.LESS_EQUAL,2*H,"C36");


                }
                else if(j.seq.equals("B") && j.if_processed == 1){

                    //constraints 31: end time of get from cass = start time of put to aligner
                    GRBLinExpr c31 = new GRBLinExpr();
                    c31.addTerm(1, ti.get(j.operations.get(0).get(0).operation_id));
                    c31.addTerm(-1, ti.get(j.operations.get(1).get(0).operation_id));
                    model.addConstr(c31, GRB.EQUAL, -problem.processes.get(j.operations.get(0).get(0).process_id).processing_times.get(0),"c31");

                    //constraints 32: end time of get from aligner = start time of put of LL; can be LLA or LLB --> disjunctions
                    //if put into LLA
                    GRBLinExpr c32 = new GRBLinExpr();
                    c32.addTerm(1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(0).operation_id)[0]);
                    c32.addTerm(-1,ti.get(j.operations.get(5).get(0).operation_id));
                    double lhs=H-problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C31a");

                    c32 = new GRBLinExpr();
                    c32.addTerm(1,ti.get(j.operations.get(5).get(0).operation_id));
                    c32.addTerm(-1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(0).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32b");

                    //if put into LLB
                    c32 = new GRBLinExpr();
                    c32.addTerm(1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(1).operation_id)[0]);
                    c32.addTerm(-1,ti.get(j.operations.get(5).get(1).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32b1");

                    c32 = new GRBLinExpr();
                    c32.addTerm(1,ti.get(j.operations.get(5).get(1).operation_id));
                    c32.addTerm(-1, ti.get(j.operations.get(3).get(0).operation_id));
                    c32.addTerm(H,aik.get(j.operations.get(5).get(1).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(3).get(0).process_id).processing_times.get(0);
                    model.addConstr(c32,GRB.LESS_EQUAL,lhs,"C32");

                    //constraints 33: end time of get from LLA/LLB = start time of put to cass A in the end
                    //if get from LLA
                    GRBLinExpr c33 = new GRBLinExpr();
                    c33.addTerm(1, ti.get(j.operations.get(14).get(0).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(14).get(0).operation_id)[0]);
                    c33.addTerm(-1,ti.get(j.operations.get(15).get(0).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(14).get(0).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33");

                    c33 = new GRBLinExpr();
                    c33.addTerm(1,ti.get(j.operations.get(15).get(0).operation_id));
                    c33.addTerm(-1, ti.get(j.operations.get(14).get(0).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(14).get(0).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(14).get(0).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33a");

                    //if get from LLB
                    c33 = new GRBLinExpr();
                    c33.addTerm(1, ti.get(j.operations.get(14).get(1).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(14).get(1).operation_id)[0]);
                    c33.addTerm(-1,ti.get(j.operations.get(15).get(0).operation_id));
                    lhs=H-problem.processes.get(j.operations.get(14).get(1).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33b");

                    c33 = new GRBLinExpr();
                    c33.addTerm(1,ti.get(j.operations.get(15).get(0).operation_id));
                    c33.addTerm(-1, ti.get(j.operations.get(14).get(1).operation_id));
                    c33.addTerm(H,aik.get(j.operations.get(14).get(1).operation_id)[0]);
                    lhs=H+problem.processes.get(j.operations.get(14).get(1).process_id).processing_times.get(0);
                    model.addConstr(c33,GRB.LESS_EQUAL,lhs,"C33b1");

                    //constraints 34: end time of get from LLA/LLB = start time of put to CHC/CHD
                    //if get from LLA and put to CHC
                    GRBLinExpr c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLA and put to CHD
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34 = new GRBLinExpr();
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34.addTerm(-1,ti.get(j.operations.get(7).get(0).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(0).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLB and put to CHC
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(0).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(0).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //if get from LLB and put to CHD
                    c34 = new GRBLinExpr();
                    c34.addTerm(1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(-1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    c34 = new GRBLinExpr();
                    c34.addTerm(-1,ti.get(j.operations.get(7).get(1).operation_id));
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(-problem.processes.get(j.operations.get(7).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(+1,ti.get(j.operations.get(8).get(1).operation_id));
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[4]);
                    c34.addTerm(H,aik.get(j.operations.get(7).get(1).operation_id)[5]);
                    c34.addTerm(H,aik.get(j.operations.get(8).get(1).operation_id)[5]);
                    model.addConstr(c34,GRB.LESS_EQUAL,2*H,"C34");

                    //constraints 35: end time of get from CHC/CHD = start time of put to LLA/LLB
                    //if get from CHC to LLA
                    GRBLinExpr c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(12).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(12).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHC to LLB
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(12).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(0).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(0).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(12).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(0).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHD to LLA
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(12).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(12).get(0).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(0).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    //if get from CHD to LLB
                    c35 = new GRBLinExpr();
                    c35.addTerm(1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(-1,ti.get(j.operations.get(12).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                    c35 = new GRBLinExpr();
                    c35.addTerm(-1,ti.get(j.operations.get(10).get(1).operation_id));
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(0),aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(-problem.processes.get(j.operations.get(10).get(1).process_id).processing_times.get(1),aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(+1,ti.get(j.operations.get(12).get(1).operation_id));
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[4]);
                    c35.addTerm(H,aik.get(j.operations.get(10).get(1).operation_id)[5]);
                    c35.addTerm(H,aik.get(j.operations.get(12).get(1).operation_id)[5]);
                    model.addConstr(c35,GRB.LESS_EQUAL,2*H,"C35");

                }

            }
            for(Job j: problem.jobs) {//for all jobs
                if (j.seq.equals("A") && (j.if_processed == 1 || j.if_processed == 2)) {

                    //constraints: F1 cannot do anything between putting into the aligner and getting it from the aligner
                    for (Operation o : problem.operations) {
                        if (o.operation_id != j.operations.get(1).get(0).operation_id && o.operation_id != j.operations.get(3).get(0).operation_id) {
                            GRBLinExpr c31a = new GRBLinExpr();
                            double lhs = 0;
                            if (aik.keySet().contains(o.operation_id)) {
                                c31a.addTerm(1, aik.get(o.operation_id)[0]);
                            } else {
                                lhs = lhs + Aik[o.operation_id][0];
                            }
                            int f1 = 0;
                            int f2 = 0;
                            for (int[] ij : bij.keySet()) {
                                if (ij[0] == j.operations.get(1).get(0).operation_id && ij[1] == o.operation_id && f1 == 0) {
                                    c31a.addTerm(1, bij.get(ij));
                                    f1 = 1;
                                }
                                if (ij[0] == o.operation_id && ij[1] == j.operations.get(3).get(0).operation_id && f2 == 0) {
                                    c31a.addTerm(1, bij.get(ij));
                                    f2 = 1;
                                }
                                if (f1 == 1 && f2 == 1) {
                                    break;
                                }
                            }
                            if (f1 == 0) {
                                lhs = lhs + Bij[j.operations.get(1).get(0).operation_id][o.operation_id];
                            }
                            if (f2 == 0) {
                                lhs = lhs + Bij[o.operation_id][j.operations.get(3).get(0).operation_id];
                            }
                            model.addConstr(c31a, GRB.LESS_EQUAL, 2 - lhs, "c31a");
                        }
                    }
                } else if (j.seq.equals("B") && (j.if_processed == 1 || j.if_processed == 2)) {

                    //constraints: F1 cannot do anything between putting into the aligner and getting it from the aligner
                    for (Operation o : problem.operations) {
                        if (o.operation_id != j.operations.get(1).get(0).operation_id && o.operation_id != j.operations.get(3).get(0).operation_id) {
                            GRBLinExpr c31a = new GRBLinExpr();
                            double lhs = 0;
                            if (aik.keySet().contains(o.operation_id)) {
                                c31a.addTerm(1, aik.get(o.operation_id)[0]);
                            } else {
                                lhs = lhs + Aik[o.operation_id][0];
                            }
                            int f1 = 0;
                            int f2 = 0;
                            for (int[] ij : bij.keySet()) {
                                if (ij[0] == j.operations.get(1).get(0).operation_id && ij[1] == o.operation_id && f1 == 0) {
                                    c31a.addTerm(1, bij.get(ij));
                                    f1 = 1;
                                }
                                if (ij[0] == o.operation_id && ij[1] == j.operations.get(3).get(0).operation_id && f2 == 0) {
                                    c31a.addTerm(1, bij.get(ij));
                                    f2 = 1;
                                }
                                if (f1 == 1 && f2 == 1) {
                                    break;
                                }
                            }
                            if (f1 == 0) {
                                lhs = lhs + Bij[j.operations.get(1).get(0).operation_id][o.operation_id];
                            }
                            if (f2 == 0) {
                                lhs = lhs + Bij[o.operation_id][j.operations.get(3).get(0).operation_id];
                            }
                            model.addConstr(c31a, GRB.LESS_EQUAL, 2 - lhs, "c31a");
                        }
                    }
                }
            }

            System.out.println("\nSeq clean  constrs added" + System.nanoTime()/1000000000.0);

            //valid inequalities
            //constraints 36: triangle inequality
            /*for (int[] ij: bij.keySet()){
                for (int[] jk: bij.keySet()){
                    for (int[] ki: bij.keySet()){
                        if(ij[1]==jk[0] && jk[1]==ki[0] && ki[1]==ij[0]){
                            GRBLinExpr c36 = new GRBLinExpr();
                            c36.addTerm(1,bij.get(ij));
                            c36.addTerm(1,bij.get(jk));
                            c36.addTerm(1,bij.get(ki));
                            model.addConstr(c36,GRB.LESS_EQUAL,2,"vA");
                        }
                    }
                }
            }*/

            /*for(Job j: problem.jobs){
                if((j.seq=="A" || j.seq=="B") && j.if_processed==1){
                    for(int i=0;i<10-1;i++){
                        if(i!=3){
                            for(int k=0;k<j.operations.get(i).size();k++){
                                for(int l=0;l<j.operations.get(i+1).size();l++){
                                    GRBLinExpr c36 = new GRBLinExpr();
                                    c36.addTerm(1,ti.get(j.operations.get(i).get(k).operation_id));
                                    c36.addTerm(-1,ti.get(j.operations.get(i+1).get(l).operation_id));
                                    model.addConstr(c36,GRB.LESS_EQUAL,0,"valid");
                                }
                            }
                        }
                    }
                }
            }

            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    for(int[] ij: bij.keySet()){
                        if(ij[0]==i.operation_id && ij[1]==j.operation_id){
                            GRBLinExpr c36 = new GRBLinExpr();
                            c36.addTerm(1,ti.get(i.operation_id));
                            c36.addTerm(-1,ti.get(j.operation_id));
                            c36.addTerm(H,bij.get(ij));
                            model.addConstr(c36,GRB.LESS_EQUAL,H,"valid");
                        }
                    }
                }
            }*/


            GRBLinExpr obj = new GRBLinExpr();
            obj.addTerm(1, C);
            model.setObjective(obj, GRB.MINIMIZE);
            model.set(GRB.DoubleParam.TimeLimit,5400);
            //if((Ajobs.size()>=20 && Bjobs.size()>=20)){
            //model.set(GRB.IntParam.SolutionLimit,20);
            //}
            model.set(GRB.IntParam.Threads,16);
            //model.set(GRB.IntParam.Method,1);
            //model.set(GRB.IntParam.BarOrder,0);
            //model.set(GRB.IntParam.Symmetry, 2);

            model.update();
            model.optimize();
            if(model.get(GRB.IntAttr.Status)==GRB.Status.INFEASIBLE){
                model.computeIIS();
                model.write("mip.ilp");
                exit(0);
            }
            if(model.get(GRB.IntAttr.Status)!=GRB.Status.INF_OR_UNBD){

                System.out.println("CURRENT BLOCK DETAILS");
                System.out.print("\nObj: "+model.get(GRB.DoubleAttr.ObjVal)+"\nBestBound: "+model.get(GRB.DoubleAttr.ObjBound));
                System.out.print("\nMIPGap: "+model.get(GRB.DoubleAttr.MIPGap)+"\nNodeCount: "+model.get(GRB.DoubleAttr.NodeCount)+"\nRuntime: "+model.get(GRB.DoubleAttr.Runtime));
                SOL= model.get(GRB.DoubleAttr.ObjVal);

                for(Integer o: aik.keySet()){
                    //if(problem.operations.get(o).job_id<problem.jobs.size()){
                    for(int k=0;k<problem.machines.size();k++){
                        Aik[o][k]=(int)aik.get(o)[k].get(GRB.DoubleAttr.X);
                    }
                    Ti[o]=ti.get(o).get(GRB.DoubleAttr.X);
                    Te[o]=te.get(o).get(GRB.DoubleAttr.X);
                    //}
                }

                for(int []ij: bij.keySet()){
                    //if(problem.operations.get(ij[0]).job_id<problem.jobs.size() && problem.operations.get(ij[1]).job_id<problem.jobs.size()){
                    Bij[ij[0]][ij[1]]=(int)bij.get(ij).get(GRB.DoubleAttr.X);
                    //}
                }

                for(int j=0;j<problem.machines.size();j++){
                    System.out.println("\nMachine-"+j+"_"+problem.machines.get(j).machine_name+":");
                    for(int i=0;i<problem.operations.size();i++){
                        int found=0;
                        for(Integer o: aik.keySet()){
                            if(o==i){
                                if((int)aik.get(o)[j].get(GRB.DoubleAttr.X)==1){
                                    //System.out.print("job_"+problem.operations.get(i).job_id+"-"+problem.processes.get(problem.operations.get(i).process_id).process_name+"-t:"+Ti[i]+"\n");
                                    System.out.print("job_"+problem.operations.get(i).job_id+"-"+problem.processes.get(problem.operations.get(i).process_id).process_name+"\t start time:"+ti.get(i).get(GRB.DoubleAttr.X)+"\t Processing time: ");
                                    for(int k=0;k<problem.processes.get(problem.operations.get(i).process_id).eligible_machines.size();k++){
                                        if(problem.processes.get(problem.operations.get(i).process_id).eligible_machines.get(k)==j){
                                            System.out.print(problem.processes.get(problem.operations.get(i).process_id).processing_times.get(k)+"\t");
                                        }
                                    }
                                    System.out.print("end time: "+te.get(i).get(GRB.DoubleAttr.X)+"\n");
                                }
                                found=1;
                                break;
                            }
                        }
                        if(found==0){
                            if(Aik[i][j]==1){
                                //System.out.print("job_"+problem.operations.get(i).job_id+"-"+problem.processes.get(problem.operations.get(i).process_id).process_name+"-t:"+Ti[i]+"\n");
                                System.out.print("job_"+problem.operations.get(i).job_id+"-"+problem.processes.get(problem.operations.get(i).process_id).process_name+"\t start time:"+Ti[i]+"\t Processing time: ");
                                for(int k=0;k<problem.processes.get(problem.operations.get(i).process_id).eligible_machines.size();k++){
                                    if(problem.processes.get(problem.operations.get(i).process_id).eligible_machines.get(k)==j){
                                        System.out.print(problem.processes.get(problem.operations.get(i).process_id).processing_times.get(k)+"\t");
                                    }
                                }
                                System.out.print("end time: "+Te[i]+"\n");
                            }
                        }
                    }
                }

                for(Job j: problem.jobs){
                    System.out.println("\nJob: "+j.job_id+"_"+j.seq);
                    for(int i=0;i<j.operations.size();i++){
                        for(Operation o: j.operations.get(i)){
                            for(int k=0;k< problem.processes.get(o.process_id).eligible_machines.size();k++){
                                if(Aik[o.operation_id][problem.processes.get(o.process_id).eligible_machines.get(k)]==1){
                                    System.out.print(problem.processes.get(o.process_id).process_name+":"+problem.machines.get(problem.processes.get(o.process_id).eligible_machines.get(k)).machine_name+":"+Ti[o.operation_id]+"\t\t");
                                }
                            }
                        }
                    }
                }

                /*for(Integer i: block_jobs){
                    int found=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if((int)la.get(i)[j].get(GRB.DoubleAttr.X)==1){
                            La[i][j]=1;
                            found=1;
                            break;
                        }
                    }
                    if(found==1){
                        problem.jobs.get(i).if_processed=2;
                    }

                    found=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if((int)lb.get(i)[j].get(GRB.DoubleAttr.X)==1){
                            Lb[i][j]=1;
                            found=1;
                            break;
                        }
                    }
                    if(found==1){
                        problem.jobs.get(i).if_processed=2;
                    }
                    found=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if((int)lc.get(i)[j].get(GRB.DoubleAttr.X)==1){
                            Lc[i][j]=1;
                            found=1;
                            break;
                        }
                    }
                    if(found==1){
                        problem.jobs.get(i).if_processed=2;
                    }
                    found=0;
                    for(int j=0;j<problem.jobs.size();j++){
                        if((int)ld.get(i)[j].get(GRB.DoubleAttr.X)==1){
                            Ld[i][j]=1;
                            found=1;
                            break;
                        }
                    }
                    if(found==1){
                        problem.jobs.get(i).if_processed=2;
                    }

                }*/

                //System.out.println("\nAjobs"+Ajobs);
                //System.out.println("\nBjobs"+Bjobs);

                /*for(Operation i: problem.operations){
                    System.out.println();
                    for(Operation j: problem.operations){
                        if(bij.get(i.operation_id).get(j.operation_id).get(GRB.DoubleAttr.X)==1) {
                            System.out.print("\n Oper_" + problem.processes.get(i.process_id).process_name + "_j:" + i.job_id + "--" + problem.processes.get(j.process_id).process_name + "_j:" + j.job_id + ":" + bij.get(i.operation_id).get(j.operation_id).get(GRB.DoubleAttr.X));
                        }
                    }
                }
                System.out.println("\n\nlC");
                for(Job job: problem.jobs){
                    System.out.println();
                    for(int j=0;j<problem.jobs.size();j++){
                        System.out.print(job.job_id+"_"+j+":"+lc.get(job.job_id).get(j).get(GRB.DoubleAttr.X)+"\t");
                    }
                }
                System.out.println("\n\nlD");
                for(Job job: problem.jobs){
                    System.out.println();
                    for(int j=0;j<problem.jobs.size();j++){
                        System.out.print(job.job_id+"_"+j+":"+ld.get(job.job_id).get(j).get(GRB.DoubleAttr.X)+"\t");
                    }
                }
                System.out.println("\n\nti");
                for(int i=0;i<ti.size();i++){
                    System.out.print(ti.get(i)+"\t");
                }
                System.out.println("\n\nbij");
                for(int i=0;i<problem.operations.size();i++){
                    System.out.println();
                    for(int j=0;j<problem.operations.size();j++){
                        System.out.print((int)bij.get(i).get(j).get(GRB.DoubleAttr.X)+"\t");
                    }
                }*/
            }else if(model.get(GRB.IntAttr.Status)==GRB.Status.INFEASIBLE){
                model.computeIIS();
                model.write("mip.ilp");
                exit(0);
            }
        }catch (GRBException e) {
            System.out.println("Error code: " + e.getErrorCode() + ". " + e.getMessage());
        }

        return SOL;
    }


}
