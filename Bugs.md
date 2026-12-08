# Bug report

## Bug N1: GET /zip-codes returns 201 instead of 200
Severity: Low
Endpoint: GET /zip-codes
Requirement reference: Swagger, GET /zip-codes — 200 OK.

Preconditions:
- Auth: Authorization: Bearer <token>
- Headers: Accept: application/json

Steps to reproduce:
1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint
3. Then I verify the response code

Actual result:
- GET /zip-codes STATUS: 201
- GET /zip-codes BODY: ["12345","ABCDE","64797","12345","12345","74310","23456"]

Expected result:
- GET /zip-codes returns HTTP 200 OK, as documented in Swagger.
- This report evaluates only the HTTP status; ZIP-code duplicates are covered in Bug N2.

Environment: http://localhost:49000
Web-service logs: not captured in the recorded run.

## Bug N2: POST /zip-codes/expand adds duplicate available ZIP codes
Severity: Medium
Endpoint: POST /zip-codes/expand
Environment: http://localhost:49000
Requirement reference: Task 20, Scenario #3 — POST /zip-codes/expand
returns 201 and leaves no duplicate ZIP codes in the available list.

### Shared preconditions

- Use valid authorization for GET /zip-codes, GET /users,
  and POST /zip-codes/expand.
- Send `Accept: application/json`. For POST, send
  `Content-Type: application/json`.
- No other client changes the ZIP-code list during reproduction.

### Variant A: ZIP already available before POST.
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
- There is duplicate of zip code = "12345" in the response body
- GET /zip-codes STATUS: 201
- GET /zip-codes BODY: ["12345","ABCDE","64797","12345"]
- The POST /zip-codes/expand status and response body were not
  captured in the recorded run.

Expected result:
- POST /zip-codes/expand does not add another "12345".
- "12345" appears once after POST, as it did before.
- The incorrect GET status 201 is reported separately in Bug N1.

### Variant B: new ZIP repeated within one POST body
Precondition:
- Before POST, call GET /zip-codes and confirm that "00001"
  occurs zero times. Call GET /users and confirm that no user
  has zipCode "00001".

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
- Web-service logs: not captured in the recorded run.

## Bug N3: POST /zip-codes/expand makes an assigned ZIP available again
Severity: Medium
Endpoint: POST /zip-codes/expand
Environment: http://localhost:49000
Requirement reference: Task 20, Scenarios #2 and #4 — submitted ZIP
codes are added to the available list, with no duplication between
available and already used ZIP codes.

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
- The exact value of `<new-zip>` and its occurrence count after POST
    were not captured in the recorded run.

Expected result:
- POST returns 201.
- "12345" remains unavailable; the new ZIP code is added once.

Evidence:
- `ZipCodesTest.usedZipCodeShouldNotBeAddedToAvailableCodes()` reported:
  "Assigned ZIP code was added back: 12345".
- The full GET /zip-codes response and the exact `<new-zip>` value
  from that run were not captured.
- Web-service logs: not available.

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

## Bug N5: Original user is not returned after PUT /users rejects an unavailable ZIP code

Severity: Critical  
Endpoint: PUT /users  
Environment: http://localhost:49000  
Requirement reference: Task 50, Scenario 2; Swagger PUT /users — HTTP 424 for an unavailable ZIP code.

### Preconditions

- The API is running.
- Valid write authorization is available for POST and PUT /users; valid read authorization is available for GET requests.
- Choose a unique user name.
- Immediately before PUT, call GET /zip-codes. Choose a five-digit ZIP
  absent from that response and use it instead of `<unavailable-zip>`
  in the PUT body.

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
- The subsequent GET /users returns HTTP 200 but finds zero users with the original unique name.
- The API results do not establish whether the record was physically deleted or changed elsewhere.

### Expected result

- PUT /users returns HTTP 424.
- The rejected update leaves the original user unchanged. GET /users still returns exactly one matching user with age 20, sex MALE and the original ZIP value.

### Impact and evidence

The rejected update does not preserve the original user's observable state.

The test selected an unavailable ZIP dynamically. Its exact value and
the full GET /zip-codes response were not captured in the recorded run.

Web-service logs: not captured in the recorded run.

`UserUpdateTest.shouldNotUpdateUserWithUnavailableZipCode` reproduced the failure twice. The assertion expected the original `UserPayload` but received an empty list (`Actual: []`).

## Bug N6: Original user is not returned after PUT /users rejects missing required fields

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
- The subsequent GET /users returns HTTP 200 but finds zero users with the original unique name.
- The API results do not establish whether the record was physically deleted or changed elsewhere.

### Expected result

- PUT /users returns HTTP 409.
- The original user remains unchanged: age 20, the original name and sex FEMALE.

### Impact and evidence

The rejected update does not preserve the original user's observable state.

The JSON above is a reproduction example. The exact outgoing HTTP
request body from the recorded test run was not captured.

Web-service logs: not captured in the recorded run.

`UserUpdateTest.shouldNotUpdateUserWhenRequiredFieldIsMissing` failed its state check: expected the original `UserPayload`, actual result was an empty list (`Actual: []`).

## Bug N7: DELETE /users reports success but does not delete a user when only required fields are sent

Severity: High  
Endpoint: DELETE /users  
Environment: http://localhost:49000  
Requirement reference: Task 60, Scenario 2; Swagger DELETE /users — `name` and `sex` are required, HTTP 204 means successful deletion.

### Preconditions

- Valid write authorization for POST and DELETE /users and read authorization for GET requests.
- ZIP code `23456` is available once and is not assigned to a user.
- Use a unique user name.

### Steps to reproduce

1. Create a user with POST /users:

   ```json
   {
     "age": 35,
     "name": "task60-required-<unique-id>",
     "sex": "MALE",
     "zipCode": "23456"
   }
   ```

2. Confirm HTTP 201, verify the user appears in GET /users, and verify `23456` is no longer available.
3. Send DELETE /users with **only the required fields**:

   ```json
   {
     "name": "task60-required-<unique-id>",
     "sex": "MALE"
   }
   ```

4. Call GET /users and GET /zip-codes.

### Actual result

- DELETE /users returns HTTP 204.
- The user still appears in GET /users.
- ZIP code `23456` remains unavailable (zero occurrences in GET /zip-codes).

### Expected result

- DELETE /users returns HTTP 204.
- The user is absent from GET /users.
- ZIP code `23456` is available again.

### Evidence

`UserDeletionTest.shouldDeleteUserWithRequiredFieldsOnly`:
- `Deleted user still exists`: expected `false`, actual `true`.
- `ZIP was not returned exactly once: 23456`: expected `1`, actual `0`.
- The JSON above is a reproduction example. The exact outgoing HTTP
  request body from the recorded test run was not captured.

These checks ran before the test's cleanup block. Web-service logs: not available.

## Bug N8: Upload with an unavailable ZIP returns 500 and partially replaces users

Severity: Critical  
Endpoint: POST /users/upload  
Environment: http://localhost:49000  
Requirement reference: Task 70, Scenario 2; Swagger response 424

### Preconditions

- Valid write authorization is available.
- ZIP `00000` is absent from the available ZIP list.
- An existing user is created and confirmed through GET /users:
  `age=20, name=task70-existing-zip-37dac013-f0a7-431d-a91d-7ff1499fcee2, sex=FEMALE, zipCode=null`.

### Steps to reproduce

1. Confirm that `00000` is absent from GET /zip-codes.
2. Create the existing user above through POST /users.
3. Confirm that GET /users returns the existing user.
4. Send POST /users/upload with multipart field `file` containing a JSON file with:
    - `age=30, name=task70-valid-37dac013-f0a7-431d-a91d-7ff1499fcee2, sex=MALE`;
    - `age=40, name=task70-invalid-zip-37dac013-f0a7-431d-a91d-7ff1499fcee2, sex=FEMALE, zipCode=00000`.
5. Call GET /users before test cleanup.

### Actual result

- POST /users/upload returns HTTP 500 (`Internal Server Error`).
- GET /users no longer returns the existing user. It returns the first, valid user from the file instead.
- The upload therefore changes observable user state despite failing.

### Expected result

- POST /users/upload returns HTTP 424.
- The existing user remains unchanged; neither user from the file is uploaded.

### Evidence

`UserUploadTest.shouldNotUploadUsersWithUnavailableZipCode` reported:
- Expected status `424`; actual status `500`.
- Expected users: the existing user only.
- Actual users: the valid user from the file only.

The multipart request is generated by the test; its exact wire body was not captured.
These state checks ran before the test's restoration code.
Web-service logs: not available.

## Bug N9: Upload with missing required sex returns 500 and partially replaces users

Severity: Critical
Endpoint: POST /users/upload
Environment: http://localhost:49000
Requirement reference: Task 70, Scenario 3; Swagger response 409

### Preconditions

- Valid write authorization is available.
- An existing user is created and confirmed through GET /users.

### Steps to reproduce

1. Record the users returned by GET /users.
2. Upload a JSON file through multipart field `file` containing two users:
    - a valid user with `name` and `sex`;
    - a user with `name` but without the required `sex` field.
3. Call GET /users before test cleanup.

### Actual result

- POST /users/upload returns HTTP 500 instead of 409.
- The subsequent GET /users, performed before test cleanup, no longer returns the users that existed before the request.
- It returns only the valid new user from the file. The user without `sex` is not returned.

### Expected result

- POST /users/upload returns HTTP 409.
- The user list remains exactly as it was before the upload.

### Evidence

`UserUploadTest.shouldNotUploadUsersWhenSexIsMissing` reported:
- Expected status `409`; actual status `500`.
- Expected the pre-upload users; actual result contained the valid user from the file.

The test serializes a `UserPayload` with `sex=null`; its `NON_NULL` setting omits `sex` from JSON. The exact multipart wire body was not captured.
State was checked before the test's restoration code. Web-service logs: not available.

### Additional reproduction: missing `name`

Test: `shouldNotUploadUsersWhenNameIsMissing`.

The uploaded JSON array contains one valid user followed by a user without
the required `name` field.

Expected: HTTP 409; the existing users remain unchanged.

Actual: HTTP 500 (`Internal Server Error`). Before the upload, GET /users
returned `Sveta` and
`task70-existing-missing-9bdffee5-c50e-47ae-a249-4c89e8913818`.
Immediately after the rejected upload, GET /users returned only
`task70-valid-missing-9bdffee5-c50e-47ae-a249-4c89e8913818`.
The state was checked before test restoration.