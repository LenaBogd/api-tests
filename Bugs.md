Bug report

## Bug N1: 
Title: Incorrect response status code for GET /zip-codes
Severity: Low
Endpoint: GET /zip-codes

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
 - 
Expected result: 
 - The response code is 200;
 - Response body: ["12345","ABCDE","64797","12345","12345","74310","23456"]
    
Note: test environment: http://localhost:49000,
      may require clean DB or dedicated test environment to reproduce consistently

## Bug N2: 
Title: Duplicates of available zip codes should not be added using Post request /zip-codes/expand
Severity: Medium
Endpoint: POST /zip-codes/expand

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
8. Then I verify that duplicates of zip code = "12345" is not present

Actual result:
There is duplicate of zip code = "12345" in the response body
GET /zip-codes STATUS: 201
GET /zip-codes BODY: ["12345","ABCDE","64797","12345"]

Expected result: 
There are no duplicates of zip code = "12345" in the response body
and response body contains each zip code at most once.
    - The response code is 200;
    - Response body: ["12345","ABCDE","64797"]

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
1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint to get all available zip codes
   Response body: ["12345","ABCDE","64797","23456"]
3. Then I take an available zip code = "23456" from the response body
4. And I create new user using Post /users request
5. And Request body contains all valid required fields and zip code = "23456"
   Request body:
   {
   "age": 10,
   "name": "Anna",
   "sex": "FEMALE",
   "zipCode": "23456"
   }
6. When I send POST request to /zip-codes/expand endpoint
7. And Request body contains zip code = "23456"
   ["23456"]
8. When I send GET request to /zip-codes endpoint 
9. Then I verify zip code = "23456" is not present

Actual result:
There is zip code = "23456" already assigned to a user in the response body
GET /zip-codes STATUS: 201
GET /zip-codes BODY: ["12345","ABCDE","64797","23456"]

Expected result: 
There is no zip code = "23456" in the response body 
and response body does not include zip codes already assigned to users.
    - The response code is 200;
    - Response body: ["12345","ABCDE","64797"]

Note: test environment: http://localhost:49000,
      may require clean DB or dedicated test environment to reproduce consistently