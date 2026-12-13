package org.example.iotms.device;

public class DuplicateDeviceException extends RuntimeException {
  public DuplicateDeviceException(String serialNumber) {
    super("A device with serial number '" + serialNumber + "' already exists");
  }
}