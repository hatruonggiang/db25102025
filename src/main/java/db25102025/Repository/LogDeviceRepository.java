package db25102025.Repository;

import db25102025.Model.LogDevice;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LogDeviceRepository extends MongoRepository<LogDevice, String> {}

