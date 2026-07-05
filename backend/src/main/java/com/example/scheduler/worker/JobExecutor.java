package com.example.scheduler.worker;

import java.util.Map;

public interface JobExecutor {
    Map<String, Object> execute(JobRun jobRun) throws Exception;
}
