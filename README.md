# Safar

**Safar** (सफ़र, "journey") is a full-stack ride-booking app in the style of Ola, Uber and Rapido, built with
**Java, Spring Boot, MySQL and plain JavaScript**. Riders book a **Cab, Auto or Bike** by voice or by picking places,
the server finds the **nearest online driver**, and the ride is started with a **PIN** the rider shares with the driver.

<img width="1200" height="650" alt="01-login" src="https://github.com/user-attachments/assets/f3f4e179-1cdb-4259-a62c-afa9bcb14bb6" />


## Features

**Rider**
- Voice booking in Hindi, Hinglish and English (for example "Charbagh se airport jana hai"), or choose places from a list
- Pickup from the browser's **GPS** or from a place list
- Three vehicle options (Cab, Auto, Bike) with upfront fare and "minutes away" for the nearest vehicle
- Live ride screen: searching animation, driver and vehicle details, route map, and a 4-digit **ride PIN**
- Cancel while searching or before the ride starts; ride history with filters and spending stats

**Driver**
- Register a vehicle (Cab, Auto or Bike), set the location by GPS or place, and go **online or offline**
- Receives ride requests with a countdown, a chime and a browser notification
- Sees the pickup point with a Google Maps link, enters the rider's PIN to start, and **finishes the ride** at the destination
- Becomes available again at the destination for the next nearest rider; earnings and history

**Platform**
- Register and log in as Rider or Driver (BCrypt passwords, hashed session tokens, role and ownership checks)
- Edit profile, change password
- Cinematic interface: parallax night city, traffic, light trails, lens flare, bokeh, route maps drawn in SVG

## Screenshots

| Choose your ride | Searching |
|---|---|
| ![Choose a ride](docs/02-choose-ride.jpg)<img width="280" height="350" alt="02-choose-ride" src="https://github.com/user-attachments/assets/75114cf3-fef5-4e48-8270-e40140a77a3e" />
 | ![Searching](docs/03-searching.jpg)<img width="280" height="350" alt="03-searching" src="https://github.com/user-attachments/assets/602af8f0-7501-47f5-948a-04a45a54af09" />
 |
| **Driver gets a request** | **Rider receives the PIN** |
| ![Driver request](docs/04-driver-request.jpg) | ![Rider PIN](docs/05-rider-pin.jpg) |
| **Driver goes to pickup and enters the PIN** | **Ride in progress** |
| ![Driver pickup](docs/06-driver-pickup.jpg) | ![Ride in progress](docs/07-driver-ride.jpg) |

## How a ride works

```
Rider: choose pickup + destination -> POST /ride/options (fare + nearest vehicle for Cab / Auto / Bike)
Rider: confirm a type             -> POST /booking/request      ride = SEARCHING, PIN created
Server: ask the NEAREST online vehicle of that type (30 s) -> declined or ignored: ask the next nearest
Driver: Accept                    -> ride = ACCEPTED   (rider now sees driver, vehicle and PIN)
Driver: goes to pickup, rider tells the PIN, driver enters it -> ride = IN_PROGRESS
Driver: Finish ride at the destination -> ride = COMPLETED, driver is free again
```
If nobody accepts within 90 seconds the ride ends as `NO_DRIVER`. A wrong PIN is allowed 5 times.

## Nearest-driver matching

`DispatchService` selects vehicles that are **online and free**, of the **requested type**, with a **recent location**
(under 3 minutes old) and within **15 km** of the pickup. Distance is the Haversine formula times a 1.3 road factor.
They are sorted by distance (`NearestRanker`) and asked **one at a time**. A background job (`DispatchScheduler`)
moves the search on when a driver does not answer in time. Optimistic locking (`@Version`) prevents two requests from
taking the same driver or ride.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 17+, Spring Boot 4, Spring MVC, Spring Data JPA (Hibernate), Bean Validation |
| Database | MySQL |
| Security | BCrypt (`spring-security-crypto`), hashed bearer tokens, `HandlerInterceptor`, role and ownership checks |
| Frontend | HTML, CSS and JavaScript (no framework), Web Speech API, Geolocation API, SVG and canvas |
| Tests | JUnit 5 (distance, ranking, fares, voice parser) |

## Project structure

```
src/main/java/com/example/safar
  controller/   REST endpoints (Auth, Booking, Cab, Ride, Voice, Location)
  service/      BookingService (ride life cycle), DispatchService, RouteService, CabService, AuthService, voice parser
  model/        JPA entities: UserAccount, Customer, Driver, Cab, Booking, Location, AuthToken
  dto/          request and response objects
  repository/   Spring Data repositories
  config/       interceptor, scheduler, password encoder, seed data
  util/         GeoUtil (Haversine), NearestRanker, RoleGuard
  exception/    custom exceptions and a global handler
src/main/resources/static   the web app (index.html, css/, js/)
```

## Run it locally

Requirements: **JDK 17 or newer**, **Maven** (or your IDE), and **MySQL 8**.

1. Start MySQL. The database `safar_rides` is created automatically on the first start.
2. If your MySQL login is not `root` / `root`, set the environment variables `DB_USERNAME` and `DB_PASSWORD`
   (see `src/main/resources/application.properties`).
3. Run `SafarApplication` from your IDE, or `mvn spring-boot:run`.
4. Open http://localhost:8080/

**Try a full ride** (use two different browsers, or one normal and one private window, because the login is kept in `localStorage`):
1. Browser A: register as a **Driver**, add a vehicle, set a location, press **Go online**.
2. Browser B: register as a **Rider**, choose a pickup and destination, pick a vehicle type, **Confirm**.
3. Browser A: **Accept** the request. Browser B shows the PIN.
4. Browser A: enter the PIN, **Start ride**, then **Finish ride**.

Voice input works in Chrome and Edge. GPS needs `localhost` or HTTPS and your permission.

## Tests

```
mvn test
```
The Spring context test needs MySQL running. The unit tests for `GeoUtil`, `NearestRanker`, `VehicleType` and
`VoiceCommandParser` need nothing external.

## Limitations and ideas

- Requests reach drivers by polling every 3 seconds. WebSockets or push notifications (FCM) would make it instant.
- Distances are estimates and the maps are schematic. Google Maps or MapmyIndia would give real routes.
- Pickup and destination use a small seeded list of Lucknow places (`LocationDataLoader`); add more rows or a places API.
- Matching scans the online vehicles of a type. A geospatial index (PostGIS or Redis GEO) would scale better.
- Sessions use a custom token and interceptor. Spring Security with JWT is the natural next step.
- No payments, surge pricing, ratings or login rate limiting yet.

## Author

Built by Saurabh as a learning project. Feedback and ideas are welcome.
