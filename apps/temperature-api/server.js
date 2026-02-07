const express = require("express");

function generateTemperatureData(location, sensorId) {
  // Generate a random temperature between 18 and 28 degrees Celsius.
  const value = 18 + Math.random() * 10;

  // If no location is provided, use a default based on sensor ID.
  if (!location) {
    switch (String(sensorId)) {
      case "1":
        location = "Living Room";
        break;
      case "2":
        location = "Bedroom";
        break;
      case "3":
        location = "Kitchen";
        break;
      default:
        location = "Unknown";
        break;
    }
  }

  // If no sensor ID is provided, generate one based on location.
  if (!sensorId) {
    switch (location) {
      case "Living Room":
        sensorId = "1";
        break;
      case "Bedroom":
        sensorId = "2";
        break;
      case "Kitchen":
        sensorId = "3";
        break;
      default:
        sensorId = "0";
        break;
    }
  }

  return {
    value: Math.round(value * 100) / 100,
    unit: "°C",
    timestamp: new Date().toISOString(),
    location,
    status: "active",
    sensor_id: String(sensorId),
    sensor_type: "temperature",
    description: `Temperature sensor in ${location}`,
  };
}

const app = express();

app.get("/health", (_req, res) => {
  res.json({ status: "ok" });
});

// Get temperature by location
app.get("/temperature", (req, res) => {
  const location = String(req.query.location || "").trim();
  if (!location) {
    res.status(400).json({ error: "Location is required" });
    return;
  }

  res.json(generateTemperatureData(location, ""));
});

// Get temperature by sensor ID
app.get("/temperature/:id", (req, res) => {
  const id = String(req.params.id || "").trim();
  if (!id) {
    res.status(400).json({ error: "Sensor ID is required" });
    return;
  }

  res.json(generateTemperatureData("", id));
});

const port = Number(process.env.PORT || 8081);
app.listen(port, "0.0.0.0", () => {
  // eslint-disable-next-line no-console
  console.log(`Temperature API starting on :${port}`);
});

