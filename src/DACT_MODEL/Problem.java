package DACT_MODEL;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Problem {

    public List<Machine> machines;
    public List<Job> jobs;
    public List<Job> Sjobs;
    public List<Process> processes;
    public List<Operation> operations;

    public Problem(List<Machine> machines, List<Job> jobs, List<Job> Sjobs,List<Process> processes,List<Operation> operations){
        this.machines=machines;
        this.jobs=jobs;
        this.Sjobs=Sjobs;
        this.operations=operations;
        this.processes=processes;
    }

    public static Problem define_problem(int na, int nb){
        System.out.println("HI");
        int N_a=na;//no: of seqA jobs
        int N_b=nb;//no: of seqB jobs
        List<Machine> machines=new ArrayList<Machine>();
        List<Job> jobs = new ArrayList<Job>();
        List<Job> Sjobs = new ArrayList<Job>();//seq start jobs
        List<Process> Processes = new ArrayList<Process>();
        List<Process> seqA_processes=new ArrayList<Process>();
        List<Process> seqB_processes=new ArrayList<Process>();
        List<Operation> operations= new ArrayList<Operation>();

        //generate all machines: list machines
         try(BufferedReader inst = new BufferedReader(new FileReader("machines.txt"))) {
             String str; int machine_count=0;Machine m;
             while ((str = inst.readLine()) != null) {
                 String[] ss =str.split(",");
                 m=new Machine(machine_count,ss[1]);
                 machines.add(m);
                 machine_count++;
             }
         }catch (IOException e) {
                System.out.println("filewrite_error: " + e);
         }

        /*for(Machine mach: machines){
            System.out.println(mach.machine_name+"--");
        }*/

         //generate all seq A jobs
        //read what is seqA
         int process_count=0;
         try(BufferedReader inst = new BufferedReader(new FileReader("seqA.csv"))) {
            String str;
            List<Integer> eligible_machines;
            List<Double> processing_times;

            Process p;

            while ((str = inst.readLine()) != null) {
                String[] ss =str.split(",");
                eligible_machines=new ArrayList<>();
                processing_times=new ArrayList<>();

                int c=2;
                do{
                    eligible_machines.add(Integer.parseInt(ss[c]));
                    processing_times.add(Double.parseDouble(ss[c+1]));
                    c=c+2;
                }while( c<ss.length);

                //System.out.println("EM:"+eligible_machines);
                //System.out.println("PT:"+processing_times);
                p=new Process(process_count,ss[1],Integer.parseInt(ss[0])-1,"A",eligible_machines,processing_times);
                seqA_processes.add(p);
                Processes.add(p);
                process_count++;
            }
         }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
         }
         /*for(Process pro: Processes){
             System.out.println(pro.process_id+"--"+ pro.step_id+"--"+pro.eligible_machines+"--"+pro.processing_times);
         }*/

         //generate all seqA jobs and all corresponding operations
        //jobs are characterized by 2-D list of operations, only one at each step can be executed.
        int operation_id=0;
        ArrayList<List<Operation>> opers;List<Operation> oper;Operation o;
        Job job; int job_id=0;
        for(int i=0;i<N_a; i++){//creating the jobs of seqA

            //creating new empty 2D list of operations for the job
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<19;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }

            for(int j=0;j<seqA_processes.size();j++){
                o=new Operation(operation_id,seqA_processes.get(j).process_id, job_id);
                opers.get(seqA_processes.get(j).step_id).add(o);
                operations.add(o);
                operation_id++;
            }

            job= new Job(job_id,"A",opers,0);
            jobs.add(job);
            job_id++;
        }

        //generate all seq B jobs
        //read what is seqB
        try(BufferedReader inst = new BufferedReader(new FileReader("seqB.csv"))) {
            String str;
            List<Integer> eligible_machines;
            List<Double> processing_times;

            Process p;

            while ((str = inst.readLine()) != null) {
                String[] ss =str.split(",");
                eligible_machines=new ArrayList<>();
                processing_times=new ArrayList<>();

                int c=2;
                do{
                    eligible_machines.add(Integer.parseInt(ss[c]));
                    processing_times.add(Double.parseDouble(ss[c+1]));
                    c=c+2;
                }while( c<ss.length);

                //System.out.println("EM:"+eligible_machines);
                //System.out.println("PT:"+processing_times);
                p=new Process(process_count,ss[1],Integer.parseInt(ss[0])-1,"B",eligible_machines,processing_times);
                seqB_processes.add(p);
                Processes.add(p);
                process_count++;
            }
        }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
        }
        /*for(Process pro: Processes){
            System.out.println(pro.process_id+"--"+ pro.step_id+"--"+pro.eligible_machines+"--"+pro.processing_times);
        }*/

        //generate all seqB jobs and all corresponding operations
        for(int i=0;i<N_b; i++){//creating the jobs of seqB

            //creating new empty 2D list of operations for the job
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<16;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }

            for(int j=0;j<seqB_processes.size();j++){
                o=new Operation(operation_id,seqB_processes.get(j).process_id, job_id);
                opers.get(seqB_processes.get(j).step_id).add(o);
                operations.add(o);
                operation_id++;
            }

            job= new Job(job_id,"B",opers,0);
            jobs.add(job);
            job_id++;
        }

        //create dummy jobs for periodic cleaning jobs
        int nA=job_id/45; //only half of the jobs need A/B chambers and then they get split between A and B, lets do an approximate 1.5 (/15*2*1.5)
        int nB=job_id/45;
        int nC=job_id/5;
        int nD=job_id/5;

        List<Integer> eligible_machines;
        List<Double> processing_times;
        Process p;

        //CHA periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(6);
        processing_times.add(30.0);
        p=new Process(process_count,"chA-clean",0,"chA",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nA;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chA",opers,0);
            jobs.add(job);
            job_id++;
        }
        process_count++;

        //CHB periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(7);
        processing_times.add(30.0);
        p=new Process(process_count,"chB-clean",0,"chB",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nB;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chB",opers,0);
            jobs.add(job);
            job_id++;
        }
        process_count++;

        //CHC periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(8);
        processing_times.add(30.0);
        p=new Process(process_count,"chC-clean",0,"chC",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nC;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chC",opers,0);
            jobs.add(job);
            job_id++;
        }
        process_count++;

        //CHD periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(9);
        processing_times.add(30.0);
        p=new Process(process_count,"chD-clean",0,"chD",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nC;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chD",opers,0);
            jobs.add(job);
            job_id++;
        }
        process_count++;

        //sequence start clean job
        //chA//lets do a bad estimate that we need only a max of 5 seq star cleans
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(6);
        processing_times.add(300.0);
        p=new Process(process_count,"chA-seq_start_clean",0,"chAS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<10;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chAS",opers,0);
            Sjobs.add(job);
            job_id++;
        }
        process_count++;

        //chB-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(7);
        processing_times.add(300.0);
        p=new Process(process_count,"chB-seq_start_clean",0,"chBS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<10;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chBS",opers,0);
            Sjobs.add(job);
            job_id++;
        }
        process_count++;

        //chC-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(8);
        processing_times.add(300.0);
        p=new Process(process_count,"chC-seq_start_clean",0,"chCS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<10;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chCS",opers,0);
            Sjobs.add(job);
            job_id++;
        }
        process_count++;

        //chD-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(9);
        processing_times.add(300.0);
        p=new Process(process_count,"chD-seq_start_clean",0,"chDS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<10;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chDS",opers,0);
            Sjobs.add(job);
            job_id++;
        }
        process_count++;

        Problem pr = new Problem(machines,jobs,Sjobs,Processes, operations);
        System.out.println("\nJObs: "+job_id);
        return(pr);
    }

    public static Problem define_CMHproblem(int na, int nb, List<Integer> Ajobs, List<Integer> Bjobs,List<Integer> Cjobs){
        System.out.println("HI");
        int N_a=na;//no: of seqA jobs
        int N_b=nb;//no: of seqB jobs
        List<Machine> machines=new ArrayList<Machine>();
        List<Job> jobs = new ArrayList<Job>();
        List<Job> Sjobs = new ArrayList<Job>();//seq start jobs
        List<Process> Processes = new ArrayList<Process>();
        List<Process> seqA_processes=new ArrayList<Process>();
        List<Process> seqB_processes=new ArrayList<Process>();
        List<Operation> operations= new ArrayList<Operation>();

        //generate all machines: list machines
        try(BufferedReader inst = new BufferedReader(new FileReader("machines.txt"))) {
            String str; int machine_count=0;Machine m;
            while ((str = inst.readLine()) != null) {
                String[] ss =str.split(",");
                m=new Machine(machine_count,ss[1]);
                machines.add(m);
                machine_count++;
            }
        }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
        }

        /*for(Machine mach: machines){
            System.out.println(mach.machine_name+"--");
        }*/

        //generate all seq A jobs
        //read what is seqA
        int process_count=0;
        try(BufferedReader inst = new BufferedReader(new FileReader("seqA.csv"))) {
            String str;
            List<Integer> eligible_machines;
            List<Double> processing_times;

            Process p;

            while ((str = inst.readLine()) != null) {
                String[] ss =str.split(",");
                eligible_machines=new ArrayList<>();
                processing_times=new ArrayList<>();

                int c=2;
                do{
                    eligible_machines.add(Integer.parseInt(ss[c]));
                    processing_times.add(Double.parseDouble(ss[c+1]));
                    c=c+2;
                }while( c<ss.length);

                //System.out.println("EM:"+eligible_machines);
                //System.out.println("PT:"+processing_times);
                p=new Process(process_count,ss[1],Integer.parseInt(ss[0])-1,"A",eligible_machines,processing_times);
                seqA_processes.add(p);
                Processes.add(p);
                process_count++;
            }
        }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
        }
         /*for(Process pro: Processes){
             System.out.println(pro.process_id+"--"+ pro.step_id+"--"+pro.eligible_machines+"--"+pro.processing_times);
         }*/

        //generate all seqA jobs and all corresponding operations
        //jobs are characterized by 2-D list of operations, only one at each step can be executed.
        int operation_id=0;
        ArrayList<List<Operation>> opers;List<Operation> oper;Operation o;
        Job job; int job_id=0;
        for(int i=0;i<N_a; i++){//creating the jobs of seqA

            //creating new empty 2D list of operations for the job
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<19;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }

            for(int j=0;j<seqA_processes.size();j++){
                o=new Operation(operation_id,seqA_processes.get(j).process_id, job_id);
                opers.get(seqA_processes.get(j).step_id).add(o);
                operations.add(o);
                operation_id++;
            }

            job= new Job(job_id,"A",opers,0);
            jobs.add(job);
            Ajobs.add(job_id);
            job_id++;
        }

        //generate all seq B jobs
        //read what is seqB
        try(BufferedReader inst = new BufferedReader(new FileReader("seqB.csv"))) {
            String str;
            List<Integer> eligible_machines;
            List<Double> processing_times;

            Process p;

            while ((str = inst.readLine()) != null) {
                String[] ss =str.split(",");
                eligible_machines=new ArrayList<>();
                processing_times=new ArrayList<>();

                int c=2;
                do{
                    eligible_machines.add(Integer.parseInt(ss[c]));
                    processing_times.add(Double.parseDouble(ss[c+1]));
                    c=c+2;
                }while( c<ss.length);

                //System.out.println("EM:"+eligible_machines);
                //System.out.println("PT:"+processing_times);
                p=new Process(process_count,ss[1],Integer.parseInt(ss[0])-1,"B",eligible_machines,processing_times);
                seqB_processes.add(p);
                Processes.add(p);
                process_count++;
            }
        }catch (IOException e) {
            System.out.println("filewrite_error: " + e);
        }
        /*for(Process pro: Processes){
            System.out.println(pro.process_id+"--"+ pro.step_id+"--"+pro.eligible_machines+"--"+pro.processing_times);
        }*/

        //generate all seqB jobs and all corresponding operations
        for(int i=0;i<N_b; i++){//creating the jobs of seqB

            //creating new empty 2D list of operations for the job
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<16;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }

            for(int j=0;j<seqB_processes.size();j++){
                o=new Operation(operation_id,seqB_processes.get(j).process_id, job_id);
                opers.get(seqB_processes.get(j).step_id).add(o);
                operations.add(o);
                operation_id++;
            }

            job= new Job(job_id,"B",opers,0);
            jobs.add(job);
            Bjobs.add(job_id);
            job_id++;
        }

        //create dummy jobs for periodic cleaning jobs
        int nA=job_id/45;
        int nB=job_id/45;
        int nC=job_id/5;
        int nD=job_id/5;

        List<Integer> eligible_machines;
        List<Double> processing_times;
        Process p;

        //CHA periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(6);
        processing_times.add(30.0);
        p=new Process(process_count,"chA-clean",0,"chA",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nA;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chA",opers,0);
            jobs.add(job);
            Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //CHB periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(7);
        processing_times.add(30.0);
        p=new Process(process_count,"chB-clean",0,"chB",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nB;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chB",opers,0);
            jobs.add(job);
            Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //CHC periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(8);
        processing_times.add(30.0);
        p=new Process(process_count,"chC-clean",0,"chC",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nC;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chC",opers,0);
            jobs.add(job);
            Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //CHD periodic clean jobs
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(9);
        processing_times.add(30.0);
        p=new Process(process_count,"chD-clean",0,"chD",eligible_machines,processing_times);
        Processes.add(p);

        for(int i=0;i<nC;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chD",opers,0);
            jobs.add(job);
            Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //sequence start clean job
        //chA
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(6);
        processing_times.add(300.0);
        p=new Process(process_count,"chA-seq_start_clean",0,"chAS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<5;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chAS",opers,0);
            Sjobs.add(job);
            //Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //chB-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(7);
        processing_times.add(300.0);
        p=new Process(process_count,"chB-seq_start_clean",0,"chBS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<5;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chBS",opers,0);
            Sjobs.add(job);
            //Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //chC-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(8);
        processing_times.add(300.0);
        p=new Process(process_count,"chC-seq_start_clean",0,"chCS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<5;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chCS",opers,0);
            Sjobs.add(job);
            //Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        //chD-sequence start clean job
        eligible_machines=new ArrayList<>();
        processing_times=new ArrayList<>();
        eligible_machines.add(9);
        processing_times.add(300.0);
        p=new Process(process_count,"chD-seq_start_clean",0,"chDS",eligible_machines,processing_times);
        Processes.add(p);
        for(int i=0;i<5;i++){
            opers=new ArrayList<List<Operation>>();
            for(int j=0;j<1;j++){//steps hardcoded here
                oper = new ArrayList<Operation>();
                opers.add(oper);
            }
            o=new Operation(operation_id,process_count, job_id);
            opers.get(0).add(o);
            operations.add(o);
            operation_id++;

            job= new Job(job_id,"chDS",opers,0);
            Sjobs.add(job);
            //Cjobs.add(job_id);
            job_id++;
        }
        process_count++;

        Problem pr = new Problem(machines,jobs,Sjobs,Processes, operations);
        System.out.println("\nJObs: "+job_id);
        /*for(Operation op: operations){
            System.out.println("o_"+op.job_id);
        }*/
        return(pr);
    }
}
