# Safar - project notes

## READ FIRST: new database
The ride model changed a lot (vehicle types, ride life cycle, driver locations), so the app now uses a
**new database called `safar_rides`** (created automatically on first start). Old users and rides in the
`safar` database are not carried over: register again. You can drop the old one: `DROP DATABASE safar;`

Run: MySQL running -> run `SafarApplication` -> open http://localhost:8080/
(set `DB_USERNAME` / `DB_PASSWORD` if your MySQL login is not root/root).

## 1. How a ride works

```
RIDER                                   SERVER                                 DRIVER
choose pickup (GPS or place)
choose destination (voice or list)
 -> POST /ride/options   ------------>  fare + nearest vehicle for CAB/AUTO/BIKE
choose Cab / Auto / Bike, Confirm
 -> POST /booking/request ----------->  ride = SEARCHING, 4-digit PIN created
"Searching for the nearest cab..."      finds the NEAREST online vehicle of that type ---> "New ride request" (30 s)
                                        decline / no answer -> next nearest driver   <--- Accept / Decline
                                        ride = ACCEPTED  <------------------------------- Accept
sees driver, vehicle, PIN               driver sees the pickup location + map link
tells the PIN to the driver  ------------------------------------------------------>  enters the PIN
                                        PIN correct -> ride = IN_PROGRESS
                                                                                       reaches destination
                                        ride = COMPLETED  <----------------------------- Finish ride (driver only)
                                        driver is available again, located at the destination
```
- **Only the driver finishes the ride.** The rider can cancel only while searching or before the start.
- If nobody accepts within 90 seconds the ride ends as NO_DRIVER.
- If a driver gives up before the start ("I can't make it"), the ride is offered to the next nearest driver.
- Wrong PIN: 5 attempts, then the ride must be cancelled and booked again.
- The PIN is only ever sent to the rider (the driver's response never contains it).

## 2. Nearest-driver matching
`DispatchService` + `NearestRanker` (pure Java, unit tested):
1. vehicles of the requested type that are **online and free**
2. with a **recent location** (updated in the last 3 minutes)
3. within **15 km** (road estimate = straight line x 1.3, Haversine formula)
4. not already asked for this ride, and not holding another unanswered request
5. sorted by distance, nearest first. One driver is asked at a time.

A background job (`DispatchScheduler`, every 3 s) moves a search forward when a driver does not answer in time.
All numbers are in `application.properties` (`safar.dispatch.*`).

Fares are fixed by the platform: Cab 30 + 12/km, Auto 20 + 9/km, Bike 15 + 6/km (`VehicleType`).

## 3. Driver location
A driver sets the location by **GPS** (button, needs browser permission, works on localhost/HTTPS) or by
**choosing a place** from the list. While online the page refreshes the location every 20 seconds.
A driver cannot go online without a location. After finishing a ride the driver's location becomes the destination.

## 4. Notifications
The driver page checks for requests every 3 seconds while online: a new request plays a chime, shows a
message and (if allowed) a browser notification, with a countdown. This is polling; WebSockets or push
(FCM) would make it instant.

## 5. API
| Method + URL | Who | Purpose |
|---|---|---|
| POST /auth/register, /auth/login | public | account + token |
| GET /auth/me, PUT /auth/profile, PUT /auth/password, POST /auth/logout | logged in | profile |
| GET /location/all | public | known places |
| POST /voice/parse | logged in | understand a spoken/typed sentence (books nothing) |
| POST /ride/options | rider | fare + nearest vehicle for Cab, Auto, Bike |
| POST /booking/request | rider | request a ride of the chosen type |
| GET /booking/my, GET /booking/{id} | rider, driver | own rides |
| GET /booking/offers | driver | ride requests waiting for my answer |
| PUT /booking/{id}/accept, /decline | driver | answer a request |
| PUT /booking/{id}/start  {"pin":"1234"} | driver | start with the rider's PIN |
| PUT /booking/{id}/complete | driver | finish the ride |
| PUT /booking/{id}/cancel | rider, driver | rider: cancel; driver: cannot make it |
| POST /cab/register, GET/PUT /cab/mine | driver | vehicle (CAB, AUTO or BIKE) |
| PUT /cab/availability | driver | go online / offline |
| PUT /cab/location, POST /cab/heartbeat | driver | set / refresh position |

## 6. Interface
- Cinematic login screen: layered night city with parallax, sun rays, lens flare, drifting clouds and bokeh,
  wet-road reflections, street lamps, cars and an auto-rickshaw with headlights, slow camera push-in.
  The dashboard keeps a softer version (moving light blobs, a faint skyline, light streaks).
- Rider: voice orb, GPS or place pickup, three vehicle cards, radar "searching" screen, driver card, PIN,
  route map, ride history.
- Driver: request card with countdown, pickup panel with Google Maps link and PIN entry, finish button,
  vehicle card with location + online switch.
- Route maps are drawn in SVG (no map service needed). `prefers-reduced-motion` turns animations off.

## 7. Tests
Run `mvn test` (the Spring context test needs MySQL). Pure-logic tests: `GeoUtilTest`, `NearestRankerTest`,
`VehicleTypeTest`, `VoiceCommandParserTest` (22 tests).

## 8. Known limits (good to mention in interviews)
- Polling every 3 s instead of WebSockets / push notifications.
- Distance is an estimate, not real road routing; maps are schematic. Google Maps / MapmyIndia would give real routes.
- Matching loops over online vehicles of the type; at scale use a geospatial index (PostGIS, Redis GEO).
- Token in localStorage, no login rate limiting, no email verification. Custom token instead of Spring Security + JWT.
- Fares are fixed per type (no surge, no waiting charges, no payment step).
- Only places in the `location` table can be pickup/destination (7 Lucknow places seeded, coordinates approximate).
