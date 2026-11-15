#!/usr/bin/env bash
echo "================================================================="
echo "  Executing Automated Batch Experiments (30+ Seeds)"
echo "================================================================="
java -jar target/disaster-rescue-1.0.0.jar --batch "$@"
