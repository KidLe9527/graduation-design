package com.graduation.collector.core;

import java.nio.file.Path;

public record CollectionResult(int rowCount, Path resultPath) {}
