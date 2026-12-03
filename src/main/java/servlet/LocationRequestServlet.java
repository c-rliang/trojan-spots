package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dao.LocationRequestDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import model.LocationRequest;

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
            List<LocationRequest> requests = requestDAO.getByStatus(status);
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
        
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userID") == null) {
            sendError(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "You must be logged in to submit a location request."
            );
            return;
        }

        int userID = (Integer) session.getAttribute("userID");
        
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

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userID") == null) {
            sendError(
                response,
                HttpServletResponse.SC_UNAUTHORIZED,
                "You must be logged in."
            );
            return null;
        }

        Object adminStatus = session.getAttribute("adminStatus");
        if (!(adminStatus instanceof Boolean) || !((Boolean) adminStatus)) {
            sendError(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                "Admin access required."
            );
            return null;
        }
        return (Integer)session.getAttribute("userID");
    }
}
