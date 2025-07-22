/*
 *
 *  * Copyright (c) Crio.Do 2019. All rights reserved
 *
 */

package com.crio.qeats.repositoryservices;

import ch.hsr.geohash.GeoHash;
import com.crio.qeats.dto.Restaurant;
import com.crio.qeats.globals.GlobalConstants;
import com.crio.qeats.models.RestaurantEntity;
import com.crio.qeats.repositories.RestaurantRepository;
import com.crio.qeats.utils.GeoLocation;
import com.crio.qeats.utils.GeoUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.inject.Provider;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.scheduling.annotation.AsyncResult;
import org.springframework.stereotype.Service;

@Primary
@Service
public class RestaurantRepositoryServiceImpl implements RestaurantRepositoryService {

  @Autowired
  private RestaurantRepository restaurantRepository;

  @Autowired
  private MongoTemplate mongoTemplate;

  @Autowired
  private ModelMapper modelMapper;

  public static final int GEOHASH_PRECISION = 7;

  private boolean isOpenNow(LocalTime time, RestaurantEntity res) {
    LocalTime openingTime = LocalTime.parse(res.getOpensAt());
    LocalTime closingTime = LocalTime.parse(res.getClosesAt());

    return time.isAfter(openingTime) && time.isBefore(closingTime);
  }

  // TODO: CRIO_TASK_MODULE_NOSQL
  // Objectives:
  // 1. Implement findAllRestaurantsCloseby.
  // 2. Remember to keep the precision of GeoHash in mind while using it as a key.
  // Check RestaurantRepositoryService.java file for the interface contract.

 @Override
  public List<Restaurant> findAllRestaurantsCloseBy(Double latitude, Double longitude,
                                                    LocalTime currentTime, Double servingRadiusInKms) {
    // Step 1: Retrieve all restaurants from MongoDB
    List<RestaurantEntity> restaurantEntities = restaurantRepository.findAll();

    List<Restaurant> nearbyRestaurants = new ArrayList<>();

    // Step 2: Filter by distance and open time
    for (RestaurantEntity entity : restaurantEntities) {
     double distance = GeoUtils.findDistanceInKm(latitude, longitude,
                                                entity.getLatitude(), entity.getLongitude());

      LocalTime openingTime = LocalTime.parse(entity.getOpensAt());
      LocalTime closingTime = LocalTime.parse(entity.getClosesAt());

      // Check if restaurant is open and within serving radius
      if (isRestaurantCloseByAndOpen(entity, currentTime, latitude, longitude, servingRadiusInKms)) {
      Restaurant restaurant = modelMapper.map(entity, Restaurant.class);
      nearbyRestaurants.add(restaurant);
      }
    }
    return nearbyRestaurants;
  }

  
  // TODO: CRIO_TASK_MODULE_NOSQL
  // Objective:
  // 1. Check if a restaurant is nearby and open. If so, it is a candidate to be returned.
  // NOTE: How far exactly is "nearby"?

  /**
   * Utility method to check if a restaurant is within the serving radius at a given time.
   * @return boolean True if restaurant falls within serving radius and is open, false otherwise
   */
  private boolean isRestaurantCloseByAndOpen(RestaurantEntity restaurantEntity,
      LocalTime currentTime, Double latitude, Double longitude, Double servingRadiusInKms) {
    if (isOpenNow(currentTime, restaurantEntity)) {
      return GeoUtils.findDistanceInKm(latitude, longitude,
          restaurantEntity.getLatitude(), restaurantEntity.getLongitude())
          < servingRadiusInKms;
    }

    return false;
  }

  @Override
public List<Restaurant> findRestaurantsByNameOrAttributes(double latitude, double longitude,
    LocalTime currentTime, String searchQuery) {
      List<RestaurantEntity> restaurantEntities = restaurantRepository.findAll();
      List<Restaurant> filteredRestaurants = new ArrayList<>();
      String search = searchQuery.toLowerCase();
    
      for (RestaurantEntity restaurantEntity : restaurantEntities) {
    
        // Check if restaurant is open at the given time
        if (!isOpenNow(currentTime, restaurantEntity)) {
          continue;
        }
    
        // Check if restaurant is within serving radius (using global constant)
        double distance = GeoUtils.findDistanceInKm(latitude, longitude,
            restaurantEntity.getLatitude(), restaurantEntity.getLongitude());
    
        if (distance > GEOHASH_PRECISION) {
          continue;
        }
    
        // Check if search query matches restaurant name or attributes (case-insensitive)
        boolean matches = restaurantEntity.getName().toLowerCase().contains(search);
    
        if (!matches && restaurantEntity.getAttributes() != null) {
          for (String attribute : restaurantEntity.getAttributes()) {
            if (attribute.toLowerCase().contains(search)) {
              matches = true;
              break;
            }
          }
        }
    
        if (matches) {
          filteredRestaurants.add(modelMapper.map(restaurantEntity, Restaurant.class));
        }
      }
    
      return filteredRestaurants;

}


}
