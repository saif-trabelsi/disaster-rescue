#!/usr/bin/env bash
echo "================================================================="
echo "  Starting Disaster Rescue Simulation (Interactive GUI Demo)"
echo "================================================================="
java -jar target/disaster-rescue-1.0.0.jar --gui "$@"
