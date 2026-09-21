Bug report

## Bug N1: Incorrect response status code for Get zip-codes api
Severity: Low
Endpoint: GET/zip-codes

Steps to reproduce:
1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint
3. Then I verify the response code

Actual result: The response code is 201
Expected result: The response code is 200

## Bug N2: Duplicated zip codes are added using Post request /zip-codes/expand
Severity: Medium
Endpoint: POST /zip-codes/expand

1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint 
3. Then I take any available {zip code} from the response body
4. When I send POST request to /zip-codes/expand endpoint
5. And Request body contains the {zip code} from step#3
6. When I send GET request to /zip-codes endpoint to get all available zip codes
7. Then I verify all available zip codes

Actual result: There is duplicated {zip code} in the response body
Expected result: There is no duplicated {zip code} in the response body

## Bug N3: Already used zip codes are added to available zip codes using Post request /zip-codes/expand
Severity: Medium
Endpoint: POST /zip-codes/expand

1. Given I am authorized user
2. When I send GET request to /zip-codes endpoint to get all available zip codes
3. Then I take any available {zip code} from the response body
4. And I create new user using Post /users request
5. And Request body contains all valid required fields and {zip code} from the step#3
6. When I send POST request to /zip-codes/expand endpoint
7. And Request body contains {zip code} from step#5
8. When I send GET request to /zip-codes endpoint to get all available zip codes
9. Then I verify all available zip codes

Actual result: There is already used {zip code} in the response body 
Expected result: There is not already used {zip code} in the response body 
