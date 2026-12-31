package com.zaki.rotationapp;

// Minimal interface for the rotation command service that runs inside Shizuku's shell context
interface IRotationService {
    // type: 0 = free (auto-rotate), 1 = lock
    // rotation: 0-3 for lock (ignored for free)
    void applyRotation(int type, int rotation);
}
