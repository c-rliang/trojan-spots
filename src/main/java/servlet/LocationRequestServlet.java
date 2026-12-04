package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dao.LocationDAO;
import dao.LocationRequestDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.LocationRequest;
import util.SessionUser;

/*
 *   GET  /locationRequests?mine=true      the logged-in user's own requests, newest first (profile page)
 *   GET  /locationRequests?status=Pending  every request with that status, oldest first (admin);
 *                                          status is Pending (the default), Approved or Rejected
 *   POST /locationRequests                 submit a request (logged in): {locationName, address, city, state,
 *                                          zipcode, locationTypes, imageURL (optional), latitude, longitude}
 *   PUT  /locationRequests                 approve or reject (admin): {requestID, action, latitude, longitude};
 *                                          the admin page starts from the requester's pin
 * Errors come back as {"success": false, "message": "..."}.
 */
@WebServlet("/locationRequests")
public class LocationRequestServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private LocationRequestDAO requestDAO;
    private Gson gson;


    @Override
    public void init() throws ServletException {
        requestDAO = new LocationRequestDAO();
        gson = new Gson();
    }


    //get (admin) -----------------------------------------

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        if ("true".equals(request.getParameter("mine"))) {
            sendMyRequests(request, response);
            return;
        }

        Integer adminID = getAdminID(request, response);
        	if (adminID == null) {
        	    return;
        	}

        String status = request.getParameter("status");
        if (status == null || status.isBlank()) {
            status = "Pending";
        }
        
        if (!status.equals("Pending")
        		&& !status.equals("Approved")
                && !status.equals("Rejected")) {
        	
            sendError(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Invalid request status."
            );
            return;
        }

        try {
            List<Map<String, Object>> requests = new ArrayList<>();
            for (LocationRequest r : requestDAO.getByStatus(status)) {
                requests.add(toJson(r));
            }
            response.setHeader("Cache-Control", "no-store");
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(gson.toJson(requests));
        }
        
        catch (SQLException e) {
            e.printStackTrace();
            sendError(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Unable to retrieve location requests."
            );
        }
    }

    //post (user) -------------------------------------------------

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        Integer userID = SessionUser.id(request);
        if (userID == null) {
            sendError(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "You must be logged in to submit a location request."
            );
            return;
        }

        try {
            LocationRequest locationRequest =gson.fromJson(
                        request.getReader(),
                        LocationRequest.class
                    );

            if (locationRequest == null
                    || locationRequest.getLocationName() == null
                    || locationRequest.getLocationName().isBlank()
                    || locationRequest.getAddress() == null
                    || locationRequest.getAddress().isBlank()
                    || locationRequest.getLocationTypes() == null
                    || locationRequest.getLocationTypes().isEmpty()) {

                sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Location name, address, and type are required."
                );
                return;
            }
            
            String problem = checkRequest(locationRequest);
            if (problem != null) {
                sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
                return;
            }

            locationRequest.setUserID(userID);

            int requestID = requestDAO.create(locationRequest);
            if (requestID == -1) {
                sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create location request."
                );
                return;
            }

            JsonObject result = new JsonObject();
            result.addProperty("success", true);
            result.addProperty("requestID", requestID);

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write(gson.toJson(result));
        }
        catch (SQLException e) {
            e.printStackTrace();
            sendError(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Database error while creating location request."
            );
        }
        catch (Exception e) {
            e.printStackTrace();
            sendError(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Invalid request data."
            );
        }
    }


    //put (admin) accept/reject request -------------------
    @Override
    protected void doPut(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        Integer adminID = getAdminID(request, response);
        if (adminID == null) {
    	    return;
    	}
        
        try {
            JsonObject body = gson.fromJson(request.getReader(),JsonObject.class);

            if (body == null || !body.has("requestID") || !body.has("action")) {
                sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "requestID and action are required."
                );
                return;
            }

            int requestID = body.get("requestID").getAsInt();
            String action = body.get("action").getAsString();
            
            //request approved -----------------------------------
            if (action.equalsIgnoreCase("approve")) {
                if (!body.has("latitude") || !body.has("longitude")) {
                    sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Latitude and longitude are required to approve a location."
                    );
                    return;
                }


                double latitude = body.get("latitude").getAsDouble();
                double longitude = body.get("longitude").getAsDouble();
                if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                        || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
                    sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Those map coordinates aren't valid."
                    );
                    return;
                }

                int locationID =
                        requestDAO.approve(
                            requestID,
                            adminID,
                            latitude,
                            longitude
                        );


                if (locationID == -1) {
                    sendError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Request was not found or has already been processed."
                    );
                    return;
                }

                JsonObject result = new JsonObject();

                result.addProperty("success", true);
                result.addProperty("status", "Approved");
                result.addProperty("locationID", locationID);

                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write(gson.toJson(result));
                return;
            }

            //request rejected -----------------------------------
            if (action.equalsIgnoreCase("reject")) {
                boolean success = requestDAO.reject(requestID, adminID);
                if (!success) {
                    sendError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Request was not found or has already been processed."
                    );
                    return;
                }
                
                JsonObject result = new JsonObject();
                result.addProperty("success", true);
                result.addProperty("status", "Rejected");

                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write(gson.toJson(result));
                return;
            }
            sendError(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Action must be approve or reject."
            );

        }
        catch (SQLException e) {
            e.printStackTrace();
            if (e.getErrorCode() == 1062) {
                sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    "This location already exists."
                );
                return;
            }
            sendError(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Database error while processing request."
            );
        }
        catch (Exception e) {
            e.printStackTrace();
            sendError(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Invalid request data."
            );
        }
    }

    //JSON helper method -----------------------------------
    private void sendError(
            HttpServletResponse response,
            int status,
            String message)
            throws IOException {

        response.setStatus(status);

        JsonObject error = new JsonObject();

        error.addProperty("success", false);
        error.addProperty("message", message);

        response.getWriter().write(
                gson.toJson(error)
        );
    }
    
    //get adminID helper method -----------------------------------
    private Integer getAdminID(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        Integer userID = SessionUser.id(request);
        if (userID == null) {
            sendError(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "You must be logged in."
            );
            return null;
        }

        if (!SessionUser.isAdmin(request)) {
            sendError(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                "Admin access required."
            );
            return null;
        }
        return userID;
    }

    //get (user) the logged-in user's own requests -----------------
    private void sendMyRequests(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.setHeader("Cache-Control", "no-store");
        Integer userID = SessionUser.id(request);
        if (userID == null) {
            sendError(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "You must be logged in."
            );
            return;
        }

        try {
            List<Map<String, Object>> list = new ArrayList<>();
            for (LocationRequest r : requestDAO.getByUser(userID)) {
                list.add(toJson(r));
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("requests", list);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(gson.toJson(body));
        }
        catch (SQLException e) {
            e.printStackTrace();
            sendError(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Unable to retrieve your location requests."
            );
        }
    }

    //check a submitted request against the Requests table -----------------
    //returns a message to show, or null if it's fine
    private static String checkRequest(LocationRequest r) {
        if (r.getLocationName().trim().length() > 100 || r.getAddress().trim().length() > 100) {
            return "Names and addresses can be at most 100 characters.";
        }
        if (r.getZipcode() == null || !r.getZipcode().trim().matches("\\d{5}")) {
            return "Zip codes are 5 digits.";
        }
        if (!LocationDAO.ALLOWED_TYPES.containsAll(r.getLocationTypes())) {
            return "Location type must be one of: " + String.join(", ", LocationDAO.ALLOWED_TYPES) + ".";
        }
        //the pin the user placed on the form's map; approving puts the location there
        Double lat = r.getLatitude();
        Double lng = r.getLongitude();
        if (lat == null || lng == null) {
            return "Please place a pin on the map where the spot is.";
        }
        if (!Double.isFinite(lat) || !Double.isFinite(lng)
                || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            return "Those map coordinates aren't valid.";
        }
        //the photo is optional: a request without one is saved with an empty imageURL
        String image = r.getImageURL() == null ? "" : r.getImageURL().trim();
        if (!image.isEmpty() && (!image.matches("(?i)https?://.+") || image.length() > 500)) {
            return "The photo link must be a web address starting with https://";
        }
        if (r.getCity() == null || r.getCity().isBlank()) {
            r.setCity("Los Angeles");
        }
        if (r.getState() == null || r.getState().isBlank()) {
            r.setState("CA");
        }
        r.setCity(r.getCity().trim());
        r.setState(r.getState().trim().toUpperCase());
        if (r.getCity().length() > 50) {
            return "City names can be at most 50 characters.";
        }
        if (!r.getState().matches("[A-Z]{2}")) {
            return "State should be a 2-letter code, like CA.";
        }
        r.setLocationName(r.getLocationName().trim());
        r.setAddress(r.getAddress().trim());
        r.setZipcode(r.getZipcode().trim());
        r.setImageURL(image);
        return null;
    }

    //one request as JSON -----------------------------------------
    private static Map<String, Object> toJson(LocationRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("requestID", r.getRequestID());
        m.put("requesterUsername", r.getRequesterUsername());
        m.put("locationName", r.getLocationName());
        m.put("address", r.getAddress());
        m.put("city", r.getCity());
        m.put("state", r.getState());
        m.put("zipcode", r.getZipcode());
        m.put("latitude", r.getLatitude());
        m.put("longitude", r.getLongitude());
        m.put("locationTypes", r.getLocationTypes());
        m.put("imageURL", r.getImageURL());
        m.put("reviewStatus", r.getReviewStatus());
        // milliseconds since 1970, so JavaScript can do new Date(ms)
        m.put("createdTime", r.getCreatedTime() == null ? null : r.getCreatedTime().getTime());
        return m;
    }
}
