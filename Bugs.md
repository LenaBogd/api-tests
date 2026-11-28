Bug report

## Bug N1: 
Title: Incorrect response status code for GET /zip-codes
Severity: Low
Endpoint: GET /zip-codes
Requirement reference: Swagger, GET /zip-codes — 200 OK.

Preconditions:
- Auth: Authorization: Bearer <token>
- Headers: Accept: application/json; Content-Type: application/json

Steps to reproduce:
1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint
3. Then I verify the response code

Actual result:
   GET /zip-codes STATUS: 201
   GET /zip-codes BODY: ["12345","ABCDE","64797","12345","12345","74310","23456"]

Expected result:
- GET /zip-codes returns HTTP 200 OK, as documented in Swagger.
- This report evaluates only the HTTP status; ZIP-code duplicates are covered in Bug N2.

Note: test environment: http://localhost:49000,
      may require clean DB or dedicated test environment to reproduce consistently

## Bug N2: 
Title: Duplicates of available zip codes should not be added using Post request /zip-codes/expand
Severity: Medium
Endpoint: POST /zip-codes/expand

### Variant A: ZIP already available before POST.
Preconditions:
- Auth: Authorization: Bearer <token>
- Headers: Accept: application/json; Content-Type: application/json

Steps to reproduce:
1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint 
   Response body: ["12345","ABCDE","64797"]
3. Then I take an available zip code = "12345" from the response body
4. When I send POST request to /zip-codes/expand endpoint
5. And Request body contains the zip code = "12345"
   ["12345"]
6. When I send GET request to /zip-codes endpoint 
7. Then I verify that duplicates of zip code = "12345" is not present

Actual result:
There is duplicate of zip code = "12345" in the response body
GET /zip-codes STATUS: 201
GET /zip-codes BODY: ["12345","ABCDE","64797","12345"]

Expected result:
- POST /zip-codes/expand does not add another "12345".
- "12345" appears once after POST, as it did before.
- The incorrect GET status 201 is reported separately in Bug N1.

### Variant B: new ZIP repeated within one POST body
Precondition:
- ZIP code "00001" is absent from the available ZIP codes and is not assigned to a user.

Steps:
1. Send POST /zip-codes/expand with body:
   ["00001","00001","00001"]
2. Send GET /zip-codes and count occurrences of "00001".

Actual result:
- POST returns 201.
- "00001" appears 3 times in GET /zip-codes.

Expected result:
- POST /zip-codes/expand returns 201.
- "00001" appears exactly once after POST, not three times.
- The incorrect GET status 201 is reported separately in Bug N1.

Evidence:
- ZipCodesTest.duplicatedZipCodesInRequestShouldBeAddedOnlyOnce:
  expected 1 occurrence, actual 3.

Note: test environment: http://localhost:49000,
      may require clean DB or dedicated test environment to reproduce consistently

## Bug N3: 
Title: Zip codes already assigned to a user should not be added to available zip codes using Post request /zip-codes/expand
Severity: Medium
Endpoint: POST /zip-codes/expand

Preconditions:
- Auth: Authorization: Bearer <token>
- Headers: Accept: application/json; Content-Type: application/json

Steps to reproduce:
1. GET /zip-codes and choose a ZIP code that occurs once and is not assigned
   to any user. In this run it was "12345".
2. POST /users with a write token, `Content-Type: application/json`,
   and body (replace `<unique-id>` with a new value):
   ```json
   {
     "age": 25,
     "name": "qa-<unique-id>",
     "sex": "FEMALE",
     "zipCode": "12345"
   }
   ```
   Confirm HTTP 201.
3. GET /zip-codes and confirm "12345" is no longer available.
4. GET /zip-codes and GET /users. Choose `<new-zip>` that is absent
   both from the available ZIP-code list and from every user's `zipCode`. 
   Record the chosen value for the test run.
5. POST /zip-codes/expand with body ["<new-zip>","12345"].
6. GET /zip-codes and check both ZIP codes.

Actual result:
- POST /zip-codes/expand returns 201.
- The assigned ZIP code "12345" appears in available ZIP codes again.

Expected result:
- POST returns 201.
- "12345" remains unavailable; the new ZIP code is added once.

Evidence:
- ZipCodesTest.usedZipCodeShouldNotBeAddedToAvailableCodes()`
  compares the complete available-ZIP list after expansion with the expected list.
  In the recorded run, the assigned ZIP "12345" appeared again.
- Web-service logs: not available.

Note: test environment: http://localhost:49000,
      may require clean DB or dedicated test environment to reproduce consistently

## Bug N4: POST /users creates duplicate name + sex
Severity: Medium
Endpoint: POST /users
Requirement reference: Task 30, Scenario #4; Swagger POST /users — 400 for duplicate name + sex.

Preconditions:
- API is running at http://localhost:49000.
- Use a valid write token for POST /users and a read token for GET /users.
- Choose a new `qa-<unique-id>` name absent from GET /users.
- Use the same `<unique-id>` in both POST requests.

Steps to reproduce:
1. POST /users with `Content-Type: application/json` and body:
   ```json
   {"name":"qa-<unique-id>","sex":"MALE"}
   ```
2. Confirm HTTP 201. GET /users and confirm exactly one user has this name and sex.
3. POST /users with the same name and sex, but a different age:
   ```json
   {"name":"qa-<unique-id>","sex":"MALE","age":30}
   ```
4. GET /users again and count users with that name and sex.

Actual result:
- Second POST returns 201.
- GET /users contains 2 users with the same name and sex.

Expected result:
- Second POST returns 400, as documented in Swagger.
- GET /users contains only the first user.

Evidence:
- UserCreationTest.doesNotCreateUserWithDuplicateNameAndSex:
  The second POST was expected to return 400 but returned 201.
  GET /users showed two records with the same name and sex instead of only
  the original record. The test also checks that the original record is unchanged.
- Web-service logs: not available.

## Bug N5: PUT /users removes an existing user when the new ZIP code is unavailable

Severity: Critical  
Endpoint: PUT /users  
Environment: http://localhost:49000  
Requirement reference: Task 50, Scenario 2; Swagger PUT /users — HTTP 424 for an unavailable ZIP code.

### Preconditions

- The API is running.
- Valid write authorization is available for POST and PUT /users; valid read authorization is available for GET requests.
- Choose a unique name and a ZIP code absent from the current GET /zip-codes response.

### Steps to reproduce

1. Create a user with POST /users:

   ```json
   {"age":20,"name":"task50-zip-<unique-id>","sex":"MALE"}
   ```

2. Confirm HTTP 201. Call GET /users and confirm exactly one user with this name exists. Use the returned record as `userToChange`.
3. Send PUT /users with a ZIP code absent from the available ZIP-code list:

   ```json
   {
     "userToChange": {
       "age": 20,
       "name": "task50-zip-<unique-id>",
       "sex": "MALE"
     },
     "userNewValues": {
       "age": 30,
       "name": "task50-zip-<unique-id>",
       "sex": "MALE",
       "zipCode": "<unavailable-zip>"
     }
   }
   ```

   Use the same unique name in both objects. Match `userToChange` to the record returned in step 2.

4. Call GET /users again and look for the original name.

### Actual result

- PUT /users returns HTTP 424.
- GET /users returns **zero** users with the original name: the existing user has disappeared.

### Expected result

- PUT /users returns HTTP 424.
- The rejected update leaves the original user unchanged. GET /users still returns exactly one matching user with age 20, sex MALE and the original ZIP value.

### Impact and evidence

A rejected update causes loss of an existing user record.

`UserUpdateTest.shouldNotUpdateUserWithUnavailableZipCode` reproduced the failure twice. The assertion expected the original `UserPayload` but received an empty list (`Actual: []`).

## Bug N6: PUT /users removes an existing user when a required field is missing

Severity: Critical  
Endpoint: PUT /users  
Environment: http://localhost:49000  
Requirement reference: Task 50, Scenario 3; Swagger PUT /users — HTTP 409 when required fields are missing.  
Related: Bug N5 describes the same data-loss symptom for an unavailable ZIP code.

### Preconditions

- Use valid write authorization for POST and PUT /users and read authorization for GET /users.
- Choose a unique user name.

### Steps to reproduce

1. Create a user with POST /users:

   ```json
   {"age":20,"name":"task50-missing-<unique-id>","sex":"FEMALE"}
   ```

2. Confirm HTTP 201. Call GET /users and confirm that exactly one user with this name exists.
3. Send PUT /users. In `userToChange`, use the record returned by GET. Omit the required `sex` field from `userNewValues`:

   ```json
   {
     "userToChange": {
       "age": 20,
       "name": "task50-missing-<unique-id>",
       "sex": "FEMALE"
     },
     "userNewValues": {
       "age": 30,
       "name": "task50-missing-<unique-id>"
     }
   }
   ```

4. Call GET /users again and search for the same unique name.

### Actual result

- PUT /users returns HTTP 409.
- GET /users returns zero users with the original name. The existing record has disappeared.

### Expected result

- PUT /users returns HTTP 409.
- The original user remains unchanged: age 20, the original name and sex FEMALE.

### Impact and evidence

A rejected update causes loss of an existing user record.

`UserUpdateTest.shouldNotUpdateUserWhenRequiredFieldIsMissing` failed its state check: expected the original `UserPayload`, actual result was an empty list (`Actual: []`).