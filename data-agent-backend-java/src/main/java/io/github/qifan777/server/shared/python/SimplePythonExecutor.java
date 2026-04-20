package io.github.qifan777.server.shared.python;

import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
public final class SimplePythonExecutor {

    private static final String DEFAULT_DOCKER_IMAGE = "continuumio/anaconda3:latest";
    private static final String DEFAULT_MEMORY_LIMIT = "512m";

    public static PythonExecutionResult execute(String pythonCode, String inputJson) {
        return execute(pythonCode, inputJson, 60);
    }

    public static PythonExecutionResult execute(String pythonCode, String inputJson, long timeoutSec) {
        Path workDirPath = null;
        try {
            workDirPath = Files.createTempDirectory("ai_python_exec_");
            File workDir = workDirPath.toFile();
            File scriptFile = new File(workDir, "script.py");
            File dataFile = new File(workDir, "input.json");

            scriptFile.writeText(pythonCode);
            dataFile.writeText(inputJson);

            if (!isDockerAvailable()) {
                return new PythonExecutionResult(
                        false,
                        "",
                        "Docker is required for Python sandbox execution but was not found. Please install/start Docker."
                );
            }

            String dockerImage = System.getenv("DATA_AGENT_PYTHON_DOCKER_IMAGE");
            String image = (dockerImage == null || dockerImage.trim().isEmpty()) 
                    ? DEFAULT_DOCKER_IMAGE : dockerImage.trim();
            String memoryLimitEnv = System.getenv("DATA_AGENT_PYTHON_MEMORY_LIMIT");
            String memoryLimit = (memoryLimitEnv == null || memoryLimitEnv.trim().isEmpty()) 
                    ? DEFAULT_MEMORY_LIMIT : memoryLimitEnv.trim();

            PythonExecutionResult dockerResult = runCommand(
                    List.of(
                            "docker", "run", "--rm", "-i",
                            "--network", "none",
                            "--cpus", "1",
                            "--memory", memoryLimit,
                            "--pids-limit", "128",
                            "--security-opt", "no-new-privileges",
                            "-v", workDir.getAbsolutePath() + ":/work:ro",
                            "-w", "/work",
                            image,
                            "python",
                            "/work/script.py"
                    ),
                    dataFile,
                    timeoutSec
            );

            if (dockerResult.isSuccess()) {
                return dockerResult;
            } else {
                return new PythonExecutionResult(
                        false,
                        dockerResult.getOutput(),
                        dockerResult.getError() + "\n\nSandbox image: " + image
                );
            }

        } catch (Exception e) {
            return new PythonExecutionResult(false, "", e.getMessage() != null ? e.getMessage() : "Unknown error occurred");
        } finally {
            if (workDirPath != null) {
                deleteRecursively(workDirPath.toFile());
            }
        }
    }

    private static PythonExecutionResult runCommand(List<String> command, File inputFile, long timeoutSec) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectInput(inputFile);
            Process process = pb.start();

            boolean completed = process.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!completed) {
                process.destroyForcibly();
                return new PythonExecutionResult(false, "", "Execution timed out after " + timeoutSec + " seconds.");
            }

            int exitCode = process.exitValue();
            String stdout = new String(process.getInputStream().readAllBytes()).trim();
            String stderr = new String(process.getErrorStream().readAllBytes()).trim();

            if (exitCode == 0) {
                return new PythonExecutionResult(true, stdout, stderr);
            } else {
                return new PythonExecutionResult(false, stdout, stderr);
            }
        } catch (Exception e) {
            return new PythonExecutionResult(false, "", e.getMessage());
        }
    }

    private static boolean isDockerAvailable() {
        try {
            ProcessBuilder pb = new ProcessBuilder("docker", "--version");
            Process process = pb.start();
            boolean completed = process.waitFor(3, TimeUnit.SECONDS);
            return completed && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }
}