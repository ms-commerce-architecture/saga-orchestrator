package com.example.saga.messaging;


import lombok.RequiredArgsConstructor;
import org.springframework.boot.json.JsonParseException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class JsonPayloadCodec {

    private final ObjectMapper mapper;

    public  String write(Object value) {
        try {
           return mapper.writeValueAsString(value);

        }catch (Exception e){
            throw  new IllegalStateException("cannot serialize Saga Message");
        }
    }


    public <T> T read(String json, Class<T> type) {
        try{
            return mapper.readValue(json, type);
        }catch (JsonParseException e){
            throw new IllegalStateException("cannot read Saga payload");
        }
    }
}
