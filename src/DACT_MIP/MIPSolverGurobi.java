package DACT_MIP;

import DACT_MODEL.Job;
import DACT_MODEL.Machine;
import DACT_MODEL.Operation;
import DACT_MODEL.Problem;
import DACT_MODEL.Process;
import com.gurobi.gurobi.*;

import java.util.ArrayList;
import java.util.HashSet;

public class MIPSolverGurobi {

    public static void solver(Problem problem){

        try{
            GRBEnv env = new GRBEnv();
            GRBModel model = new GRBModel(env);
            model.set(GRB.StringAttr.ModelName, "");
            int H=4000;

            //DEC VARS
            //cont variable for makespan
            GRBVar C = model.addVar(0, H,1, GRB.CONTINUOUS, "C");

            //cont variables for operation start times
            ArrayList<GRBVar> ti = new ArrayList<>();
            for(Operation i: problem.operations){
                ti.add(model.addVar(0, H,0,GRB.CONTINUOUS,"t_"+Integer.toString(i.operation_id)));
            }

            //int variables alpha
            ArrayList<ArrayList<GRBVar>> aik = new ArrayList<ArrayList<GRBVar>>();
            for(Operation i: problem.operations){
                ArrayList<GRBVar> ai = new ArrayList<>();
                for(Machine k: problem.machines){
                    ai.add(model.addVar(0,1,1, GRB.CONTINUOUS, "a_"+Integer.toString(i.operation_id)+"_"+Integer.toString(k.machine_id)));
                }
                aik.add(ai);
            }

            //int vars beta
            ArrayList<ArrayList<GRBVar>> bij= new ArrayList<ArrayList<GRBVar>>();
            for(Operation i: problem.operations){
                ArrayList<GRBVar> bi = new ArrayList<>();
                for(Operation j: problem.operations){
                    bi.add(model.addVar(0,1,1, GRB.CONTINUOUS, "bij_"+Integer.toString(j.operation_id)));
                }
                bij.add(bi);
            }

            //int variable chamber position: each job has a chamber position if it is processed in that chamber
            //position for job A:2-D list (job, label)
            ArrayList<ArrayList<GRBVar>> la= new ArrayList<ArrayList<GRBVar>>();
            for(Job i: problem.jobs){
                ArrayList<GRBVar> lai = new ArrayList<>();
                for(int j=0;j<problem.jobs.size();j++){
                    lai.add(model.addVar(0,problem.jobs.size(),1, GRB.BINARY, "la_"+Integer.toString(i.job_id)+"_"+Integer.toString(j)));
                }
                la.add(lai);
            }

            //position for job A:2-D list (job, label)
            ArrayList<ArrayList<GRBVar>> lb= new ArrayList<ArrayList<GRBVar>>();
            for(Job i: problem.jobs){
                ArrayList<GRBVar> lai = new ArrayList<>();
                for(int j=0;j<problem.jobs.size();j++){
                    lai.add(model.addVar(0,problem.jobs.size(),1, GRB.BINARY, "lb_"+Integer.toString(i.job_id)+"_"+Integer.toString(j)));
                }
                lb.add(lai);
            }

            //position for job A:2-D list (job, label)
            ArrayList<ArrayList<GRBVar>> lc= new ArrayList<ArrayList<GRBVar>>();
            for(Job i: problem.jobs){
                ArrayList<GRBVar> lai = new ArrayList<>();
                for(int j=0;j<problem.jobs.size();j++){
                    lai.add(model.addVar(0,problem.jobs.size(),1, GRB.BINARY, "lc_"+Integer.toString(i.job_id)+"_"+Integer.toString(j)));
                }
                lc.add(lai);
            }

            //position for job A:2-D list (job, label)
            ArrayList<ArrayList<GRBVar>> ld= new ArrayList<ArrayList<GRBVar>>();
            for(Job i: problem.jobs){
                ArrayList<GRBVar> lai = new ArrayList<>();
                for(int j=0;j<problem.jobs.size();j++){
                    lai.add(model.addVar(0,problem.jobs.size(),1, GRB.BINARY, "ld_"+Integer.toString(i.job_id)+"_"+Integer.toString(j)));
                }
                ld.add(lai);
            }

            //valid inequality
            for(int i=0;i<problem.operations.size();i++){
                for(int j=i+1;j<problem.operations.size();j++){
                    GRBLinExpr c2 = new GRBLinExpr();
                    c2.addTerm(1,bij.get(i).get(j));
                    c2.addTerm(1,bij.get(j).get(i));
                    model.addConstr(c2,GRB.LESS_EQUAL,1,"bij+bji<=1");
                }
            }
            //setting ti=0 for the first task
            model.addConstr(ti.get(problem.jobs.get(0).operations.get(0).get(0).operation_id), GRB.EQUAL,0,"t0=0");

            //bii=0;
            for(Operation i: problem.operations){
                model.addConstr(bij.get(i.operation_id).get(i.operation_id), GRB.EQUAL, 0, "bii=0");
            }

            //if i and j do not have any machines in common, then bij=0;
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    HashSet s1= new HashSet(problem.processes.get(i.process_id).eligible_machines);
                    HashSet s2=new HashSet(problem.processes.get(j.process_id).eligible_machines);
                    s1.retainAll(s2);
                    if(s1.isEmpty()){
                        model.addConstr(bij.get(i.operation_id).get(j.operation_id), GRB.EQUAL, 0, "bij0");
                    }
                }
            }

            //CONSTRAINTS
            //constraints 2: exactly one operation in each step of a job is assigned to a compatible machine
            for(Job j: problem.jobs){
                if(j.seq=="A" || j.seq=="B"){
                    for(int i=0;i<j.operations.size();i++) {//for each step of job j
                        GRBLinExpr c2 = new GRBLinExpr();
                        GRBLinExpr c2all = new GRBLinExpr();//no ineligible machines are assigned// or just not use those values in the end
                        for(Operation o: j.operations.get(i)) {
                            for(int k: problem.processes.get(o.process_id).eligible_machines) {
                                c2.addTerm(1, aik.get(o.operation_id).get(k));
                            }

                            for(Machine m: problem.machines) {
                                c2all.addTerm(1, aik.get(o.operation_id).get(m.machine_id));
                            }
                        }
                        model.addConstr(c2, GRB.EQUAL, 1, "c2"+Integer.toString(i));
                        model.addConstr(c2all, GRB.EQUAL, 1, "c2all"+Integer.toString(i));
                    }
                }
            }

            for(Operation o: problem.operations){
                GRBLinExpr c2 = new GRBLinExpr();
                for(int k=0;k<problem.machines.size();k++) {
                    c2.addTerm(1, aik.get(o.operation_id).get(k));
                }
                model.addConstr(c2, GRB.LESS_EQUAL, 1, "c2_a"+Integer.toString(o.operation_id));
            }

            //constraints 3: start time of the operation in step i is greater than or equal to the start time of the operation in step i-1 plus its processing time,
            //except for the LL pump and vent operations (IMPLEMENT THIS)
            for(Job job: problem.jobs){
                if(job.seq=="A"){
                    for(int i=1;i<job.operations.size();i++){
                        for(int j=0;j<job.operations.get(i).size();j++){
                            if(problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=4 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=6 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=14 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=16){
                                for(int k=0;k<job.operations.get(i-1).size();k++){
                                    GRBLinExpr c3 = new GRBLinExpr();
                                    c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                    for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                        c3.addTerm((-1)*problem.processes.get(job.operations.get(i-1).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(i-1).get(k).operation_id).get(problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)));
                                    }
                                    c3.addTerm(-1,ti.get(job.operations.get(i-1).get(k).operation_id));
                                    model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3");
                                }
                            }
                        }

                    }
                }
                if(job.seq=="B"){
                    for(int i=1;i<job.operations.size();i++){
                        for(int j=0;j<job.operations.get(i).size();j++){
                            if(problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=4 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=6 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=11 && problem.processes.get(job.operations.get(i).get(j).process_id).step_id!=13){
                                for(int k=0;k<job.operations.get(i-1).size();k++){
                                    GRBLinExpr c3 = new GRBLinExpr();
                                    c3.addTerm(1,ti.get(job.operations.get(i).get(j).operation_id));

                                    for(int l=0;l<problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.size();l++){
                                        c3.addTerm((-1)*problem.processes.get(job.operations.get(i-1).get(k).process_id).processing_times.get(l), aik.get(job.operations.get(i-1).get(k).operation_id).get(problem.processes.get(job.operations.get(i-1).get(k).process_id).eligible_machines.get(l)));
                                    }
                                    c3.addTerm(-1,ti.get(job.operations.get(i-1).get(k).operation_id));
                                    model.addConstr(c3, GRB.GREATER_EQUAL, 0, "c3");
                                }
                            }
                        }

                    }
                }
            }

            //constraints 4: operations assigned to the same machine if i happens after j
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(i!=j){
                        for(int k=0;k<problem.processes.get(i.process_id).eligible_machines.size();k++){
                            for(int kk=0;kk<problem.processes.get(j.process_id).eligible_machines.size();kk++){
                                if(problem.processes.get(i.process_id).eligible_machines.get(k)== problem.processes.get(j.process_id).eligible_machines.get(kk)){
                                    GRBLinExpr c4 = new GRBLinExpr();
                                    c4.addTerm(1,ti.get(j.operation_id));
                                    c4.addTerm(-1,ti.get(i.operation_id));
                                    c4.addTerm(H,aik.get(i.operation_id).get(problem.processes.get(i.process_id).eligible_machines.get(k)));
                                    c4.addTerm(H,aik.get(j.operation_id).get(problem.processes.get(j.process_id).eligible_machines.get(kk)));
                                    c4.addTerm(-H,bij.get(i.operation_id).get(j.operation_id));
                                    model.addConstr(c4,GRB.LESS_EQUAL,(2*H-problem.processes.get(j.process_id).processing_times.get(kk)), "c4");
                                }
                            }
                        }
                    }
                }
            }

            //constraints 5: operations assigned to the same machine if j happens after i
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(i!=j){
                        for(int k=0;k<problem.processes.get(i.process_id).eligible_machines.size();k++){
                            for(int kk=0;kk<problem.processes.get(j.process_id).eligible_machines.size();kk++){
                                if(problem.processes.get(i.process_id).eligible_machines.get(k)== problem.processes.get(j.process_id).eligible_machines.get(kk)){
                                    GRBLinExpr c4 = new GRBLinExpr();
                                    c4.addTerm(1,ti.get(i.operation_id));
                                    c4.addTerm(-1,ti.get(j.operation_id));
                                    c4.addTerm(H,aik.get(i.operation_id).get(problem.processes.get(i.process_id).eligible_machines.get(k)));
                                    c4.addTerm(H,aik.get(j.operation_id).get(problem.processes.get(j.process_id).eligible_machines.get(kk)));
                                    c4.addTerm(H,bij.get(i.operation_id).get(j.operation_id));
                                    model.addConstr(c4,GRB.LESS_EQUAL,(3*H-problem.processes.get(i.process_id).processing_times.get(k)), "c4");
                                }
                            }
                        }
                    }
                }
            }

            //constraints 6: define C
            for(Operation o: problem.operations){
                GRBLinExpr c6 = new GRBLinExpr();
                c6.addTerm(1,ti.get(o.operation_id));
                for(int k=0;k<problem.processes.get(o.process_id).eligible_machines.size();k++){
                    c6.addTerm(problem.processes.get(o.process_id).processing_times.get(k), aik.get(o.operation_id).get(problem.processes.get(o.process_id).eligible_machines.get(k)));
                }
                c6.addTerm(-1,C);
                model.addConstr(c6, GRB.LESS_EQUAL,0,"c6"+Integer.toString(o.operation_id));
            }


            for(Job j: problem.jobs){//for all jobs
                if(j.seq=="A"){
                    //constraints 7: LL vent and put to LL compatibility
                    //LLA, automatically implies ll vent B means put to LLB, all constraints therefore only written for LLA
                    GRBLinExpr c7a = new GRBLinExpr();
                    c7a.addTerm(1,aik.get(j.operations.get(4).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c7a.addTerm(-1,aik.get(j.operations.get(5).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c7a, GRB.EQUAL,0,"c7a"+Integer.toString(j.job_id));

                    //constraints 8: put to LL and LL pump compatibility
                    //LLA
                    GRBLinExpr c8a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c8a.addTerm(1,aik.get(j.operations.get(5).get(0).operation_id).get(m.machine_id));
                    }
                    c8a.addTerm(-1,aik.get(j.operations.get(6).get(0).operation_id).get(2));
                    model.addConstr(c8a, GRB.EQUAL,0,"c8a"+Integer.toString(j.job_id));

                    //constraints 9: LL pump and get from LL
                    //LLA
                    GRBLinExpr c9a = new GRBLinExpr();
                    c9a.addTerm(1,aik.get(j.operations.get(6).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c9a.addTerm(-1,aik.get(j.operations.get(7).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c9a, GRB.EQUAL,0,"c9a"+Integer.toString(j.job_id));

                    //constraints 10: get from LL and put to CH - blade compatibility
                    //writing for B1
                    GRBLinExpr c10b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(7).size();i++){
                        c10b1.addTerm(1,aik.get(j.operations.get(7).get(i).operation_id).get(4));
                    }
                    for(int i=0;i<j.operations.get(8).size();i++){
                        c10b1.addTerm(-1,aik.get(j.operations.get(8).get(i).operation_id).get(4));
                    }
                    model.addConstr(c10b1, GRB.EQUAL,0,"c10b1"+Integer.toString(j.job_id));

                    //constraints 11: put to CH, CH compatibility
                    //writing for CHA
                    GRBLinExpr c11a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c11a.addTerm(1,aik.get(j.operations.get(8).get(0).operation_id).get(m.machine_id));
                    }
                    c11a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id).get(6));
                    model.addConstr(c11a, GRB.EQUAL,0,"c11a"+Integer.toString(j.job_id));

                    //constraints 12: CH and get from CH compatibility
                    //CHA
                    GRBLinExpr c12a = new GRBLinExpr();
                    c12a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id).get(6));
                    for(Machine m: problem.machines){
                        c12a.addTerm(1,aik.get(j.operations.get(10).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c12a, GRB.EQUAL,0,"c12a"+Integer.toString(j.job_id));

                    //constraints 13: get from CHAB and put to CHCD - blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c13b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(10).size();i++){
                        c13b1.addTerm(1,aik.get(j.operations.get(10).get(i).operation_id).get(4));
                    }
                    for(int i=0;i<j.operations.get(11).size();i++){
                        c13b1.addTerm(-1,aik.get(j.operations.get(11).get(i).operation_id).get(4));
                    }
                    model.addConstr(c13b1, GRB.EQUAL,0,"c13b1"+Integer.toString(j.job_id));

                    //constraints 14: put to CHCD, CHCD compatibility
                    //writing for CHC
                    GRBLinExpr c14c = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c14c.addTerm(1,aik.get(j.operations.get(11).get(0).operation_id).get(m.machine_id));
                    }
                    c14c.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id).get(8));
                    model.addConstr(c14c, GRB.EQUAL,0,"c14c"+Integer.toString(j.job_id));

                    //constraints 15: CHCD process and get from CH compatibility
                    //CHC
                    GRBLinExpr c15c = new GRBLinExpr();
                    c15c.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id).get(8));
                    for(Machine m: problem.machines){
                        c15c.addTerm(1,aik.get(j.operations.get(13).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c15c, GRB.EQUAL,0,"c15c"+Integer.toString(j.job_id));

                    //constraints 16: get from CHCD and put to LL blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c16b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(13).size();i++){
                        c16b1.addTerm(1,aik.get(j.operations.get(13).get(i).operation_id).get(4));
                    }
                    for(int i=0;i<j.operations.get(15).size();i++){
                        c16b1.addTerm(-1,aik.get(j.operations.get(15).get(i).operation_id).get(4));
                    }
                    model.addConstr(c16b1, GRB.EQUAL,0,"c16b1"+Integer.toString(j.job_id));

                    //constraints 17: LL pump and put to LL compatibility
                    GRBLinExpr c17a = new GRBLinExpr();
                    c17a.addTerm(1,aik.get(j.operations.get(14).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c17a.addTerm(-1,aik.get(j.operations.get(15).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c17a, GRB.EQUAL,0,"c17a"+Integer.toString(j.job_id));

                    //constraints 18: put to LL and LL vent compatibility
                    //LLA
                    GRBLinExpr c18a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c18a.addTerm(1,aik.get(j.operations.get(15).get(0).operation_id).get(m.machine_id));
                    }
                    c18a.addTerm(-1,aik.get(j.operations.get(16).get(0).operation_id).get(2));
                    model.addConstr(c18a, GRB.EQUAL,0,"c18a"+Integer.toString(j.job_id));

                    //constraints 19: LL vent and get from LL
                    //LLA
                    GRBLinExpr c19a = new GRBLinExpr();
                    c19a.addTerm(1,aik.get(j.operations.get(16).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c19a.addTerm(-1,aik.get(j.operations.get(17).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c19a, GRB.EQUAL,0,"c19a"+Integer.toString(j.job_id));
                }

                if(j.seq=="B"){
                    //constraints 7: LL vent and put to LL compatibility
                    //LLA, automatically implies ll vent B means put to LLB, all constraints therefore only written for LLA
                    GRBLinExpr c7a = new GRBLinExpr();
                    c7a.addTerm(1,aik.get(j.operations.get(4).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c7a.addTerm(-1,aik.get(j.operations.get(5).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c7a, GRB.EQUAL,0,"c7aB"+Integer.toString(j.job_id));

                    //constraints 8: put to LL and LL pump compatibility
                    //LLA
                    GRBLinExpr c8a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c8a.addTerm(1,aik.get(j.operations.get(5).get(0).operation_id).get(m.machine_id));
                    }
                    c8a.addTerm(-1,aik.get(j.operations.get(6).get(0).operation_id).get(2));
                    model.addConstr(c8a, GRB.EQUAL,0,"c8aB"+Integer.toString(j.job_id));

                    //constraints 9: LL pump and get from LL
                    //LLA
                    GRBLinExpr c9a = new GRBLinExpr();
                    c9a.addTerm(1,aik.get(j.operations.get(6).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c9a.addTerm(-1,aik.get(j.operations.get(7).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c9a, GRB.EQUAL,0,"c9aB"+Integer.toString(j.job_id));

                    //constraints 10: get from LL and put to CH - blade compatibility
                    //writing for B1
                    GRBLinExpr c10b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(7).size();i++){
                        c10b1.addTerm(1,aik.get(j.operations.get(7).get(i).operation_id).get(4));
                    }
                    for(int i=0;i<j.operations.get(8).size();i++){
                        c10b1.addTerm(-1,aik.get(j.operations.get(8).get(i).operation_id).get(4));
                    }
                    model.addConstr(c10b1, GRB.EQUAL,0,"c10b1B"+Integer.toString(j.job_id));

                    //constraints 11: put to CH, CH compatibility
                    //writing for CHC
                    GRBLinExpr c11a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c11a.addTerm(1,aik.get(j.operations.get(8).get(0).operation_id).get(m.machine_id));
                    }
                    c11a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id).get(8));
                    model.addConstr(c11a, GRB.EQUAL,0,"c11aB"+Integer.toString(j.job_id));

                    //constraints 12: CH and get from CH compatibility
                    //CHC
                    GRBLinExpr c12a = new GRBLinExpr();
                    c12a.addTerm(-1,aik.get(j.operations.get(9).get(0).operation_id).get(8));
                    for(Machine m: problem.machines){
                        c12a.addTerm(1,aik.get(j.operations.get(10).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c12a, GRB.EQUAL,0,"c12aB"+Integer.toString(j.job_id));

                    //constraints 16: get from CHCD and put to LL blade compatibility
                    //Writing for Blade1
                    GRBLinExpr c16b1 = new GRBLinExpr();
                    for(int i=0;i<j.operations.get(10).size();i++){
                        c16b1.addTerm(1,aik.get(j.operations.get(10).get(i).operation_id).get(4));
                    }
                    for(int i=0;i<j.operations.get(12).size();i++){
                        c16b1.addTerm(-1,aik.get(j.operations.get(12).get(i).operation_id).get(4));
                    }
                    model.addConstr(c16b1, GRB.EQUAL,0,"c16b1B"+Integer.toString(j.job_id));

                    //constraints 17: LL pump and put to LL compatibility
                    GRBLinExpr c17a = new GRBLinExpr();
                    c17a.addTerm(1,aik.get(j.operations.get(12).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c17a.addTerm(-1,aik.get(j.operations.get(12).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c17a, GRB.EQUAL,0,"c17aB"+Integer.toString(j.job_id));

                    //constraints 18: put to LL and LL vent compatibility
                    //LLA
                    GRBLinExpr c18a = new GRBLinExpr();
                    for(Machine m: problem.machines){
                        c18a.addTerm(1,aik.get(j.operations.get(12).get(0).operation_id).get(m.machine_id));
                    }
                    c18a.addTerm(-1,aik.get(j.operations.get(13).get(0).operation_id).get(2));
                    model.addConstr(c18a, GRB.EQUAL,0,"c18aB"+Integer.toString(j.job_id));

                    //constraints 19: LL vent and get from LL
                    //LLA
                    GRBLinExpr c19a = new GRBLinExpr();
                    c19a.addTerm(1,aik.get(j.operations.get(13).get(0).operation_id).get(2));
                    for(Machine m: problem.machines){
                        c19a.addTerm(-1,aik.get(j.operations.get(14).get(0).operation_id).get(m.machine_id));
                    }
                    model.addConstr(c19a, GRB.EQUAL,0,"c19aB"+Integer.toString(j.job_id));
                }
            }

            //constraints 20: symmetry breaking - identical jobs start in lexicographic order for each sequence
            for(int i=0;i<problem.jobs.size()-1;i++){
                if(problem.jobs.get(i).seq==problem.jobs.get(i+1).seq){
                    GRBLinExpr c7 = new GRBLinExpr();
                    c7.addTerm(1,ti.get(problem.jobs.get(i).operations.get(0).get(0).operation_id));
                    c7.addTerm(-1,ti.get(problem.jobs.get(i+1).operations.get(0).get(0).operation_id));
                    model.addConstr(c7, GRB.LESS_EQUAL,0,"c6"+Integer.toString(i));
                }
            }

            //constraints 21: each seqA JOB has a position in la/lb and in lc/ld, SIMILARLY seqB job,chA, chB, chC, chD jobs
            for(Job j: problem.jobs){
                if(j.seq=="A"){
                    GRBLinExpr c21ab = new GRBLinExpr();
                    GRBLinExpr c21cd = new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21ab.addTerm(1, la.get(j.job_id).get(pos));
                        c21ab.addTerm(1, lb.get(j.job_id).get(pos));

                        c21cd.addTerm(1, lc.get(j.job_id).get(pos));
                        c21cd.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21ab,GRB.EQUAL,1,"c21ab_jobA_"+Integer.toString(j.job_id));
                    model.addConstr(c21cd,GRB.EQUAL,1,"c21cd_jobA_"+Integer.toString(j.job_id));
                }

                if(j.seq=="B"){
                    GRBLinExpr c21cd = new GRBLinExpr();
                    GRBLinExpr c21ab = new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){

                        c21ab.addTerm(1, la.get(j.job_id).get(pos));
                        c21ab.addTerm(1, lb.get(j.job_id).get(pos));

                        c21cd.addTerm(1, lc.get(j.job_id).get(pos));
                        c21cd.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21ab,GRB.EQUAL,0,"c21ab_jobB_"+Integer.toString(j.job_id));//no assignments in ch A and B
                    model.addConstr(c21cd,GRB.EQUAL,1,"c21cd_jobB_"+Integer.toString(j.job_id));
                }

                if(j.seq=="chA"){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id).get(pos));
                        c21chB.addTerm(1, lb.get(j.job_id).get(pos));
                        c21chC.addTerm(1, lc.get(j.job_id).get(pos));
                        c21chD.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,1,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }

                if(j.seq=="chB"){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id).get(pos));
                        c21chB.addTerm(1, lb.get(j.job_id).get(pos));
                        c21chC.addTerm(1, lc.get(j.job_id).get(pos));
                        c21chD.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,1,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }
                if(j.seq=="chC"){//System.out.println("\nYESC");
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id).get(pos));
                        c21chB.addTerm(1, lb.get(j.job_id).get(pos));
                        c21chC.addTerm(1, lc.get(j.job_id).get(pos));
                        c21chD.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,1,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,0,"c21chD_"+Integer.toString(j.job_id));
                }
                if(j.seq=="chD"){
                    GRBLinExpr c21chA=new GRBLinExpr();
                    GRBLinExpr c21chB=new GRBLinExpr();
                    GRBLinExpr c21chC=new GRBLinExpr();
                    GRBLinExpr c21chD=new GRBLinExpr();
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c21chA.addTerm(1, la.get(j.job_id).get(pos));
                        c21chB.addTerm(1, lb.get(j.job_id).get(pos));
                        c21chC.addTerm(1, lc.get(j.job_id).get(pos));
                        c21chD.addTerm(1, ld.get(j.job_id).get(pos));
                    }
                    model.addConstr(c21chA,GRB.LESS_EQUAL,0,"c21chA_"+Integer.toString(j.job_id));
                    model.addConstr(c21chB,GRB.LESS_EQUAL,0,"c21chB_"+Integer.toString(j.job_id));
                    model.addConstr(c21chC,GRB.LESS_EQUAL,0,"c21chC_"+Integer.toString(j.job_id));
                    model.addConstr(c21chD,GRB.LESS_EQUAL,1,"c21chD_"+Integer.toString(j.job_id));
                }
            }

            //constraints 22: linking constraints la and aik
            for(Job job: problem.jobs){
                if(job.seq=="A"){

                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    GRBLinExpr c22AB = new GRBLinExpr();//linking constraints lb and aik
                    GRBLinExpr c22AC = new GRBLinExpr();//linking constraints lc and aik
                    GRBLinExpr c22AD = new GRBLinExpr();//linking constraints ld and aik

                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,la.get(job.job_id).get(pos));
                        c22AB.addTerm(1,lb.get(job.job_id).get(pos));
                        c22AC.addTerm(1,lc.get(job.job_id).get(pos));
                        c22AD.addTerm(1,ld.get(job.job_id).get(pos));
                    }

                    c22AA.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id).get(6));
                    model.addConstr(c22AA,GRB.EQUAL,0,"c22AA_"+Integer.toString(job.job_id));

                    c22AB.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id).get(7));
                    model.addConstr(c22AB,GRB.EQUAL,0,"c22AB_"+Integer.toString(job.job_id));

                    c22AC.addTerm(-1,aik.get(job.operations.get(12).get(0).operation_id).get(8));
                    model.addConstr(c22AC,GRB.EQUAL,0,"c22AC_"+Integer.toString(job.job_id));

                    c22AD.addTerm(-1,aik.get(job.operations.get(12).get(0).operation_id).get(9));
                    model.addConstr(c22AD,GRB.EQUAL,0,"c22AD_"+Integer.toString(job.job_id));
                }

                if(job.seq=="B"){

                    GRBLinExpr c22BC = new GRBLinExpr();//linking constraints lc and aik
                    GRBLinExpr c22BD = new GRBLinExpr();//linking constraints ld and aik

                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22BC.addTerm(1,lc.get(job.job_id).get(pos));
                        c22BD.addTerm(1,ld.get(job.job_id).get(pos));
                    }

                    c22BC.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id).get(8));
                    model.addConstr(c22BC,GRB.EQUAL,0,"c22BC_"+Integer.toString(job.job_id));

                    c22BD.addTerm(-1,aik.get(job.operations.get(9).get(0).operation_id).get(9));
                    model.addConstr(c22BD,GRB.EQUAL,0,"c22BD_"+Integer.toString(job.job_id));
                }
                if(job.seq=="chA"){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,la.get(job.job_id).get(pos));
                    }
                    c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id).get(6));
                    model.addConstr(c22AA,GRB.EQUAL,0,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq=="chB"){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,lb.get(job.job_id).get(pos));
                    }
                    c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id).get(7));
                    model.addConstr(c22AA,GRB.EQUAL,0,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq=="chC"){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,lc.get(job.job_id).get(pos));
                    }
                    c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id).get(8));
                    model.addConstr(c22AA,GRB.EQUAL,0,"c22AA_"+Integer.toString(job.job_id));
                }
                if(job.seq=="chD"){
                    GRBLinExpr c22AA = new GRBLinExpr();//linking constraints la and aik
                    for(int pos=0;pos<problem.jobs.size();pos++){
                        c22AA.addTerm(1,ld.get(job.job_id).get(pos));
                    }
                    c22AA.addTerm(-1,aik.get(job.operations.get(0).get(0).operation_id).get(9));
                    model.addConstr(c22AA,GRB.EQUAL,0,"c22AA_"+Integer.toString(job.job_id));
                }

            }

            //constraints 23: periodic cleaning of CH at multiples of the period and no cleaning assigned in other positions
            //chamber A, B
            for(int i=0;i<problem.jobs.size();i++){//no cleaning assigned in other positions
                if((i+1)%16!=0){
                    GRBLinExpr c23A = new GRBLinExpr();
                    GRBLinExpr c23B = new GRBLinExpr();
                    for(int j=0;j<problem.jobs.size();j++){
                        if(problem.jobs.get(j).seq=="chA"){
                            c23A.addTerm(1,la.get(j).get(i));
                        }
                        if(problem.jobs.get(j).seq=="chB"){
                            c23B.addTerm(1,lb.get(j).get(i));
                        }
                    }
                    model.addConstr(c23A, GRB.EQUAL,0, "c23A");
                    model.addConstr(c23B, GRB.EQUAL,0, "c23B");
                }
            }
            for(int i=1;i<problem.jobs.size()/16;i++){
                GRBLinExpr c23A = new GRBLinExpr();
                GRBLinExpr c23B = new GRBLinExpr();
                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).seq!="chA"){
                        c23A.addTerm(1,la.get(j).get(i*(16)-2));
                    }
                    if(problem.jobs.get(j).seq!="chB"){
                        c23B.addTerm(1,lb.get(j).get(i*(16)-2));
                    }
                }
                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).seq=="chA"){
                        c23A.addTerm(-1,la.get(j).get(i*(16)-1));
                    }
                    if(problem.jobs.get(j).seq=="chB"){
                        c23A.addTerm(-1,lb.get(j).get(i*(16)-1));
                    }
                }
                model.addConstr(c23A, GRB.EQUAL,0, "c23A");
                model.addConstr(c23B, GRB.EQUAL,0, "c23B");
            }

            //chamber C,D
            for(int i=0;i<problem.jobs.size();i++){//no cleaning assigned in other positions
                if((i+1)%4!=0){
                    GRBLinExpr c23C = new GRBLinExpr();
                    GRBLinExpr c23D = new GRBLinExpr();
                    for(int j=0;j<problem.jobs.size();j++){
                        if(problem.jobs.get(j).seq=="chC"){
                            c23C.addTerm(1,lc.get(j).get(i));
                        }
                        if(problem.jobs.get(j).seq=="chD"){
                            c23D.addTerm(1,ld.get(j).get(i));
                        }
                    }
                    model.addConstr(c23C, GRB.EQUAL,0, "c23C");
                    model.addConstr(c23D, GRB.EQUAL,0, "c23D");
                }
            }
            for(int i=1;i<problem.jobs.size()/4;i++){
                GRBLinExpr c23C = new GRBLinExpr();
                GRBLinExpr c23D = new GRBLinExpr();
                for(int j=0;j<problem.jobs.size();j++){
                    if(problem.jobs.get(j).seq!="chC"){
                        c23C.addTerm(1,lc.get(j).get(i*(4)-2));
                    }
                    if(problem.jobs.get(j).seq!="chD"){
                        c23D.addTerm(1,ld.get(j).get(i*(4)-2));
                    }
                }
                for(int j=0;j<problem.jobs.size();j++){
                    //System.out.print("\nJ: "+j);
                    if(problem.jobs.get(j).seq=="chC"){
                        c23C.addTerm(-1,lc.get(j).get(i*(4)-1));
                    }
                    if(problem.jobs.get(j).seq=="chD"){
                        c23D.addTerm(-1,ld.get(j).get(i*(4)-1));
                    }
                }
                model.addConstr(c23C, GRB.EQUAL,0, "c23C");
                model.addConstr(c23D, GRB.EQUAL,0, "c23D");
            }

            //constraints 24: label implementation
            int M=problem.jobs.size();
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(problem.processes.get(i.process_id).process_name=="CHAB process" && problem.processes.get(j.process_id).seq=="CHAB process" && i!=j){
                        GRBLinExpr c24A = new GRBLinExpr();//for CHA
                        GRBLinExpr c24B = new GRBLinExpr();//for CHA
                        for(int pos=0;pos<problem.jobs.size();pos++){
                            c24A.addTerm(pos, la.get(i.job_id).get(pos));
                            c24A.addTerm(-pos, la.get(j.job_id).get(pos));

                            c24B.addTerm(pos, lb.get(i.job_id).get(pos));
                            c24B.addTerm(-pos, lb.get(j.job_id).get(pos));
                        }
                        c24A.addTerm(M,aik.get(i.operation_id).get(6));
                        c24A.addTerm(M,aik.get(j.operation_id).get(6));
                        c24A.addTerm(M,bij.get(i.operation_id).get(j.operation_id));
                        model.addConstr(c24A,GRB.LESS_EQUAL,(3*M-1), "C24A");

                        c24B.addTerm(M,aik.get(i.operation_id).get(7));
                        c24B.addTerm(M,aik.get(j.operation_id).get(7));
                        c24B.addTerm(M,bij.get(i.operation_id).get(j.operation_id));
                        model.addConstr(c24B,GRB.LESS_EQUAL,(3*M-1), "C24B");
                    }
                }
            }

            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(problem.processes.get(i.process_id).process_name=="CHCD process" && problem.processes.get(j.process_id).seq=="CHCD process" && i!=j){
                        GRBLinExpr c24C = new GRBLinExpr();//for CHA
                        GRBLinExpr c24D = new GRBLinExpr();//for CHA
                        for(int pos=0;pos<problem.jobs.size();pos++){
                            c24C.addTerm(pos, lc.get(i.job_id).get(pos));
                            c24C.addTerm(-pos, lc.get(j.job_id).get(pos));

                            c24D.addTerm(pos, ld.get(i.job_id).get(pos));
                            c24D.addTerm(-pos, ld.get(j.job_id).get(pos));
                        }
                        c24C.addTerm(M,aik.get(i.operation_id).get(8));
                        c24C.addTerm(M,aik.get(j.operation_id).get(8));
                        c24C.addTerm(M,bij.get(i.operation_id).get(j.operation_id));
                        model.addConstr(c24C,GRB.LESS_EQUAL,(3*M-1), "C24C");

                        c24D.addTerm(M,aik.get(i.operation_id).get(9));
                        c24D.addTerm(M,aik.get(j.operation_id).get(9));
                        c24D.addTerm(M,bij.get(i.operation_id).get(j.operation_id));
                        model.addConstr(c24D,GRB.LESS_EQUAL,(3*M-1), "C24D");
                    }
                }
            }

            //constraints 25: symmetry breaking and arrangement of labels
            for(int pos=0;pos<problem.jobs.size()-1;pos++){
                GRBLinExpr c25A = new GRBLinExpr();
                GRBLinExpr c25B = new GRBLinExpr();
                GRBLinExpr c25C = new GRBLinExpr();
                GRBLinExpr c25D = new GRBLinExpr();

                for(int j=0;j<problem.jobs.size();j++){
                    c25A.addTerm(1, la.get(j).get(pos));
                    c25A.addTerm(-1, la.get(j).get(pos+1));

                    c25B.addTerm(1, lb.get(j).get(pos));
                    c25B.addTerm(-1, lb.get(j).get(pos+1));

                    c25C.addTerm(1, lc.get(j).get(pos));
                    c25C.addTerm(-1, lc.get(j).get(pos+1));

                    c25D.addTerm(1, ld.get(j).get(pos));
                    c25D.addTerm(-1, ld.get(j).get(pos+1));
                }
                model.addConstr(c25A,GRB.GREATER_EQUAL,0,"C25A");
                model.addConstr(c25B,GRB.GREATER_EQUAL,0,"C25B");
                model.addConstr(c25C,GRB.GREATER_EQUAL,0,"C25C");
                model.addConstr(c25D,GRB.GREATER_EQUAL,0,"C25D");
            }

            //fix first job to take pos 0 in A/B and C/D
            GRBLinExpr c25AB = new GRBLinExpr();
            GRBLinExpr c25CD= new GRBLinExpr();
            c25AB.addTerm(1,la.get(problem.jobs.get(0).job_id).get(0));
            //c25AB.addTerm(1,lb.get(problem.jobs.get(0).job_id).get(0));
            model.addConstr(c25AB,GRB.EQUAL,1,"fix positions AB");

            c25CD.addTerm(1,lc.get(problem.jobs.get(0).job_id).get(0));
            //c25CD.addTerm(1,ld.get(problem.jobs.get(0).job_id).get(0));
            model.addConstr(c25CD,GRB.EQUAL,1,"fix positions CD");

            //constraints 26: each position can have at most one job
            for(int pos=0;pos<problem.jobs.size();pos++){
                GRBLinExpr c26A = new GRBLinExpr();
                GRBLinExpr c26B = new GRBLinExpr();
                GRBLinExpr c26C = new GRBLinExpr();
                GRBLinExpr c26D = new GRBLinExpr();

                for(int j=0;j<problem.jobs.size();j++){
                    c26A.addTerm(1, la.get(j).get(pos));
                    c26B.addTerm(1, lb.get(j).get(pos));
                    c26C.addTerm(1, lc.get(j).get(pos));
                    c26D.addTerm(1, ld.get(j).get(pos));
                }
                model.addConstr(c26A,GRB.LESS_EQUAL,1,"C25A");
                model.addConstr(c26B,GRB.LESS_EQUAL,1,"C25B");
                model.addConstr(c26C,GRB.LESS_EQUAL,1,"C25C");
                model.addConstr(c26D,GRB.LESS_EQUAL,1,"C25D");
            }

            //constraints 27: link time labels and labels
            for(int pos=0;pos<problem.jobs.size()-1;pos++){
                for(Operation i: problem.operations){
                    for(Operation j: problem.operations){
                        if(i!=j && i.job_id<problem.jobs.size() && j.job_id<problem.jobs.size()){

                            if(problem.processes.get(i.process_id).eligible_machines.contains(6) && problem.processes.get(j.process_id).eligible_machines.contains(6)){
                                GRBLinExpr c27A = new GRBLinExpr();
                                c27A.addTerm(1, ti.get(i.operation_id));
                                c27A.addTerm(-1, ti.get(j.operation_id));
                                c27A.addTerm(H, la.get(i.job_id).get(pos));
                                c27A.addTerm(H, la.get(j.job_id).get(pos+1));
                                int index=0;
                                for(int k:problem.processes.get(i.process_id).eligible_machines){
                                    if(k==6){
                                        break;
                                    }index++;
                                }
                                model.addConstr(c27A, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index)), "C27A");
                            }

                            if(problem.processes.get(i.process_id).eligible_machines.contains(7) && problem.processes.get(j.process_id).eligible_machines.contains(7)){
                                GRBLinExpr c27B = new GRBLinExpr();
                                c27B.addTerm(1, ti.get(i.operation_id));
                                c27B.addTerm(-1, ti.get(j.operation_id));
                                c27B.addTerm(H, lb.get(i.job_id).get(pos));
                                c27B.addTerm(H, lb.get(j.job_id).get(pos+1));
                                int index=0;
                                for(int k:problem.processes.get(i.process_id).eligible_machines){
                                    if(k==7){
                                        break;
                                    }index++;
                                }
                                model.addConstr(c27B, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index)), "C27B");
                            }

                            if(problem.processes.get(i.process_id).eligible_machines.contains(8) && problem.processes.get(j.process_id).eligible_machines.contains(8)){
                                GRBLinExpr c27C = new GRBLinExpr();
                                c27C.addTerm(1, ti.get(i.operation_id));
                                c27C.addTerm(-1, ti.get(j.operation_id));
                                c27C.addTerm(H, lc.get(i.job_id).get(pos));
                                c27C.addTerm(H, lc.get(j.job_id).get(pos+1));
                                int index=0;
                                for(int k:problem.processes.get(i.process_id).eligible_machines){
                                    if(k==8){
                                        break;
                                    }index++;
                                }
                                model.addConstr(c27C, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index)), "C27C");
                            }

                            if(problem.processes.get(i.process_id).eligible_machines.contains(9) && problem.processes.get(j.process_id).eligible_machines.contains(9)){
                                GRBLinExpr c27D = new GRBLinExpr();
                                c27D.addTerm(1, ti.get(i.operation_id));
                                c27D.addTerm(-1, ti.get(j.operation_id));
                                c27D.addTerm(H, ld.get(i.job_id).get(pos));
                                c27D.addTerm(H, ld.get(j.job_id).get(pos+1));
                                int index=0;
                                for(int k:problem.processes.get(i.process_id).eligible_machines){
                                    if(k==9){
                                        break;
                                    }index++;
                                }
                                model.addConstr(c27D, GRB.LESS_EQUAL,(2*H-problem.processes.get(i.process_id).processing_times.get(index)), "C27D");
                            }

                        }
                    }
                }
            }

            //constraints 28: assign a sequence clean whenever A succeeds B
            for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    if(i!=j){
                        Process p1=problem.processes.get(i.process_id);
                        Process p2=problem.processes.get(j.process_id);
                        if(p1.seq=="B" && p2.seq=="A" && (p1.process_name=="CHAB process" ||p1.process_name=="CHCD process") && (p2.process_name=="CHAB process" ||p2.process_name=="CHCD process") ){
                            GRBLinExpr c27D = new GRBLinExpr();
                            GRBLinExpr c27Da = new GRBLinExpr();
                            c27D.addTerm(1,bij.get(i.operation_id).get(j.operation_id));
                            c27Da.addTerm(1,bij.get(i.operation_id).get(j.operation_id));
                            for(Operation s: problem.operations){
                                if(s.job_id>=problem.jobs.size()){
                                    c27D.addTerm(-1,bij.get(i.operation_id).get(s.operation_id));
                                    c27Da.addTerm(-1,bij.get(s.operation_id).get(j.operation_id));
                                }
                            }
                            model.addConstr(c27D,GRB.LESS_EQUAL,0,"c27D");
                            model.addConstr(c27Da,GRB.LESS_EQUAL,0,"c27Da");
                        }

                    }
                }
            }

            //Cosntraints 29: link bij and aik variables
            for(Operation i: problem.operations){
                for(Operation s: problem.operations) {
                    Process p1 = problem.processes.get(i.process_id);
                    Process p2 = problem.processes.get(s.process_id);
                    if (p1.seq == "B" && s.job_id > problem.jobs.size() && (p1.process_name == "CHAB process" || p1.process_name == "CHCD process")) {
                        GRBLinExpr c29 = new GRBLinExpr();

                        c29.addTerm(1, bij.get(i.operation_id).get(s.operation_id));
                        for (int k : p2.eligible_machines) {
                            c29.addTerm(-1, aik.get(s.operation_id).get(k));
                        }
                        model.addConstr(c29, GRB.LESS_EQUAL, 0, "c29");
                    }
                }
            }

            for(Operation s: problem.operations){
                for(Operation j: problem.operations) {
                    Process p1 = problem.processes.get(s.process_id);
                    Process p2 = problem.processes.get(j.process_id);
                    if (p2.seq == "A" && s.job_id > problem.jobs.size() && (p2.process_name == "CHAB process" || p2.process_name == "CHCD process")) {
                        GRBLinExpr c29 = new GRBLinExpr();

                        c29.addTerm(1, bij.get(s.operation_id).get(j.operation_id));
                        for (int k : p1.eligible_machines) {
                            c29.addTerm(-1, aik.get(s.operation_id).get(k));
                        }
                        model.addConstr(c29, GRB.LESS_EQUAL, 0, "c29");
                    }
                }
            }

            //constraints 30: link bij and aik variables, the machine in which the seq clean is implemented must be the same
            for(Operation i: problem.operations){
                for(Operation s: problem.operations) {
                    Process p1 = problem.processes.get(i.process_id);
                    Process p2 = problem.processes.get(s.process_id);
                    if (p1.seq == "B" && s.job_id > problem.jobs.size() && (p1.process_name == "CHAB process" || p1.process_name == "CHCD process")) {

                        for (int k : p1.eligible_machines) {
                            GRBLinExpr c30 = new GRBLinExpr();
                            c30.addTerm(1, aik.get(i.operation_id).get(k));
                            c30.addTerm(-1, aik.get(s.operation_id).get(k));
                            c30.addTerm(M, bij.get(i.operation_id).get(s.operation_id));
                            model.addConstr(c30, GRB.LESS_EQUAL, M, "c30");
                        }
                    }
                }
            }

            GRBLinExpr obj = new GRBLinExpr();
            obj.addTerm(1, C);
            model.setObjective(obj, GRB.MINIMIZE);
            model.set(GRB.DoubleParam.TimeLimit,36000);
            model.set(GRB.IntParam.Threads,64);
            model.set(GRB.IntParam.Method,1);
            model.set(GRB.IntParam.BarOrder,0);

            //branch priority
            /*for(int j=0;j<problem.machines.size();j++) {
                for(int i=0;i<problem.operations.size();i++){
                    aik.get(i).get(j).set(GRB.IntAttr.BranchPriority,100);
                }
            }*/
            /*for(Operation i: problem.operations){
                for(Operation j: problem.operations){
                    bij.get(i.operation_id).get(j.operation_id).set(GRB.IntAttr.BranchPriority,100);
                }
            }*/

            model.update();
            model.optimize();
            if(model.get(GRB.IntAttr.Status) !=GRB.Status.INF_OR_UNBD){

                for(int j=0;j<problem.machines.size();j++) {
                    System.out.println("\nMachine-"+j+"_"+problem.machines.get(j).machine_name+":");
                    for(int i=0;i<problem.operations.size();i++){
                        if((int) aik.get(i).get(j).get(GRB.DoubleAttr.X)==1){
                            System.out.print("job_"+problem.operations.get(i).job_id+"-"+problem.processes.get(problem.operations.get(i).process_id).process_name+"\t stat time:"+ti.get(i).get(GRB.DoubleAttr.X)+"\t Processing time: ");
                            for(int k=0;k<problem.processes.get(problem.operations.get(i).process_id).eligible_machines.size();k++){
                                if(problem.processes.get(problem.operations.get(i).process_id).eligible_machines.get(k)==j){
                                    System.out.print(problem.processes.get(problem.operations.get(i).process_id).processing_times.get(k)+"\n");
                                }
                            }
                        }
                    }
                }

                for(Job j: problem.jobs){
                    System.out.println("\nJob: "+j.job_id+"_"+j.seq);
                    for(int i=0;i<j.operations.size();i++){
                        for(Operation o: j.operations.get(i)){
                            for(int k=0;k< problem.processes.get(o.process_id).eligible_machines.size();k++){
                                if(aik.get(o.operation_id).get(problem.processes.get(o.process_id).eligible_machines.get(k)).get(GRB.DoubleAttr.X)==1){
                                    System.out.print(problem.processes.get(o.process_id).process_name+":"+problem.machines.get(problem.processes.get(o.process_id).eligible_machines.get(k)).machine_name+":"+ti.get(o.operation_id).get(GRB.DoubleAttr.X)+"\t\t");
                                }
                            }
                        }
                    }
                }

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
            }else{
                model.computeIIS();
                model.write("mip.ilp");
            }
        }
        catch (GRBException e) {
            System.out.println("Error code: " + e.getErrorCode() + ". " + e.getMessage());
        }
    }

}
