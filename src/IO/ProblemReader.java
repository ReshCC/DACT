package IO;

import FJSP_MODEL.Job;
import FJSP_MODEL.Machine;
import FJSP_MODEL.Operation;
import FJSP_MODEL.Problem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ProblemReader {

    public Problem read_problem(){
        List<Job> jobs = new ArrayList<>();
        List<Machine> machines = new ArrayList<>();
        List<Operation> operations = new ArrayList<>();

        for(int i=0;i<3;i++){
            Machine m = new Machine(i);
            machines.add(m);
        }

        List<Operation> operationList = new ArrayList<>();
        List<Integer> eligible_m = new ArrayList<>();
        List<Double> processing_times = new ArrayList<Double>();

        //CREATE ISNTANCE
        int operation_id=0;
        for(int i=0;i<3;i++){//REQUIRES REWRITING, STANDARD INSTANCE FORMAT- REPLACE

            //create a job
            if(i==0){

                operationList = new ArrayList<>();

                //op 1
                eligible_m= Arrays.asList(0);
                processing_times = Arrays.asList(3.0);

                Operation o = new Operation(operation_id, eligible_m, processing_times);
                operationList.add(o); operations.add(o);operation_id++;

                //op 2
                eligible_m= Arrays.asList(1,2);
                processing_times = Arrays.asList(2.0,2.0);

                o = new Operation(operation_id, eligible_m, processing_times);
                operationList.add(o); operations.add(o);operation_id++;

                Job job = new Job(i, operationList);
                jobs.add(job);
            }

            if(i==1){
                operationList = new ArrayList<>();

                //op 1
                eligible_m= Arrays.asList(0);
                processing_times = Arrays.asList(2.0);

                Operation o = new Operation(operation_id, eligible_m, processing_times);
                operationList.add(o); operations.add(o);operation_id++;

                //op 2
                eligible_m= Arrays.asList(1,2);
                processing_times = Arrays.asList(4.0,4.0);

                o = new Operation(operation_id, eligible_m, processing_times);
                operationList.add(o); operations.add(o);operation_id++;

                Job job = new Job(i, operationList);
                jobs.add(job);
            }

            if(i==2){
                operationList = new ArrayList<>();

                //op 1
                eligible_m= Arrays.asList(1,2);
                processing_times = Arrays.asList(3.0,3.0);

                Operation o = new Operation(operation_id, eligible_m, processing_times);
                operationList.add(o); operations.add(o);operation_id++;

                Job job = new Job(i, operationList);
                jobs.add(job);
            }
        }

        //CREATE PROBLEM OBJECT
        Problem problem= new Problem(machines, jobs, operations);

        return(problem);
    }
}
