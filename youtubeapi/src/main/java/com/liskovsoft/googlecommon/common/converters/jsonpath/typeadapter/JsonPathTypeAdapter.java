package com.liskovsoft.googlecommon.common.converters.jsonpath.typeadapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.ParseContext;
import com.jayway.jsonpath.PathNotFoundException;
import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPathObj;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath;
import com.liskovsoft.googlecommon.common.helpers.ReflectionHelper;

import java.io.InputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fills the model classes (fields marked with {@link JsonPath}) from a json response.
 * <p>
 * The work is done by a per class plan that is made once: the constructor, the annotated fields and their paths.
 * The nested objects are passed on as the already parsed Gson elements (no serialization and no second parse),
 * and the simple paths ($.a.b.c) are looked up in the elements directly: JsonPath is used only for the paths that
 * need it ([*], filters etc.) and a missing property is not an exception.
 */
public class JsonPathTypeAdapter<T> {
    private static final String TAG = JsonPathTypeAdapter.class.getSimpleName();
    private static final Object NOT_FOUND = new Object();
    private static final ConcurrentHashMap<Class<?>, ClassPlan> PLANS = new ConcurrentHashMap<>();
    private final ParseContext mParser;
    private final Class<?> mType;

    public JsonPathTypeAdapter(ParseContext parser, Class<?> type) {
        mParser = parser;
        mType = type;
    }

    public JsonPathTypeAdapter(ParseContext parser, Type type) {
        mParser = parser;
        mType = (Class<?>) type;
    }

    @SuppressWarnings("unchecked")
    public final T read(InputStream is) {
        is = process(is);


        return readProcessed(is);
    }

    @SuppressWarnings("unchecked")
    private T readProcessed(InputStream is) {
        JsonElement root = null;

        String[] jsonPath = getJsonPath(getGenericType().getAnnotations());

        if (jsonPath != null) { // annotation on the same collection class
            DocumentContext parser = mParser.parse(is);
            for (String path : jsonPath) {
                try {
                    root = toElement(parser.read(path));
                    break;
                } catch (PathNotFoundException e) {
                    Log.e(TAG, e.getMessage());
                }
            }
        } else { // annotation on field
            String jsonContent = Helpers.toString(is);

            if (jsonContent != null) {
                root = mParser.parse(jsonContent).json();
            }
        }

        return (T) readType(getGenericType(), root);
    }

    /**
     * Enable additional processing like skipping first line etc
     */
    protected InputStream process(InputStream is) {
        return is;
    }

    private Class<?> getGenericType() {
        return mType;
    }

    private Object readType(Class<?> type, JsonElement json) {
        if (type == null || json == null) {
            return null;
        }

        ClassPlan plan = getPlan(type);

        if (plan.constructor == null) {
            return null;
        }

        Object obj = null;
        boolean done = false;

        try {
            obj = plan.constructor.newInstance();

            Source source = new Source(json);

            for (FieldPlan field : plan.fields) {
                boolean result = processField(field, obj, type, source);

                // At least one field is set
                if (result) {
                    done = true;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return done ? obj : null;
    }

    private boolean processField(FieldPlan plan, Object obj, Class<?> type, Source source) {
        boolean done = false;
        Field field = plan.field;

        Object jsonVal = null;

        for (int i = 0; i < plan.paths.length; i++) {
            Object val = readPath(plan, i, source);

            if (val != NOT_FOUND) {
                jsonVal = val;
                break;
            }

            Log.d(TAG, "%s: Path not found: %s", type.getSimpleName(), plan.paths[i]);
        }

        if (jsonVal == null) {
            return false;
        }

        try {
            if (plan.isJsonPathObj) {
                Object val = readType(field.getType(), toElement(jsonVal));
                field.set(obj, val);
            } else if (jsonVal instanceof JsonArray) {
                List<Object> list = null;
                Class<?> myType = plan.listType;

                if (myType == null) {
                    Log.e(TAG, "Please, supply generic field for the list type: " + field);
                    return false;
                }

                for (JsonElement jsonObj : (JsonArray) jsonVal) {
                    Object item;

                    if (jsonObj instanceof JsonPrimitive) {
                        item = parsePrimitive((JsonPrimitive) jsonObj);
                    } else {
                        item = readType(myType, jsonObj);
                    }

                    if (item != null) {
                        if (list == null) {
                            list = new ArrayList<>();
                        }

                        list.add(item);
                    }
                }

                field.set(obj, list);
            } else if (jsonVal instanceof JsonPrimitive) {
                Object val = parsePrimitive((JsonPrimitive) jsonVal);

                field.set(obj, val);
            } else if (jsonVal instanceof JsonObject) {
                Object val = readType(field.getType(), (JsonObject) jsonVal);
                field.set(obj, val);
            }

            done = field.get(obj) != null; // field is set
        } catch (IllegalArgumentException e) {
            Log.d(TAG, "%s: Incompatible json value found %s. Same path on different types?", field.getType().getSimpleName(), jsonVal);
        } catch (IllegalAccessException e) {
            Log.d(TAG, "%s: Illegal access with value %s.", field.getType().getSimpleName(), jsonVal);
        }

        return done;
    }

    /**
     * @return the json element or {@link #NOT_FOUND} (what JsonPath reports with PathNotFoundException)
     */
    private Object readPath(FieldPlan plan, int index, Source source) {
        String[] names = plan.names[index];

        if (names.length > 0 || plan.complete[index]) {
            // The leading plain properties are definite: when one of them is absent JsonPath fails with PathNotFoundException too
            Object val = descend(source.json, names);

            if (val == NOT_FOUND || plan.complete[index]) {
                return val;
            }
        }

        try {
            return source.document(mParser).read(plan.paths[index]);
        } catch (PathNotFoundException e) {
            return NOT_FOUND;
        }
    }

    private static Object descend(JsonElement root, String[] names) {
        JsonElement element = root;

        for (String name : names) {
            if (!(element instanceof JsonObject)) {
                return NOT_FOUND;
            }

            element = ((JsonObject) element).get(name);

            if (element == null) {
                return NOT_FOUND;
            }
        }

        return element;
    }

    private JsonElement toElement(Object jsonVal) {
        if (jsonVal instanceof JsonElement) {
            return (JsonElement) jsonVal;
        }

        return mParser.parse(String.valueOf(jsonVal)).json();
    }

    private static ClassPlan getPlan(Class<?> type) {
        ClassPlan plan = PLANS.get(type);

        if (plan == null) {
            plan = createPlan(type);
            ClassPlan prev = PLANS.putIfAbsent(type, plan);

            if (prev != null) {
                plan = prev;
            }
        }

        return plan;
    }

    private static ClassPlan createPlan(Class<?> type) {
        Constructor<?> constructor = null;

        try {
            constructor = type.getConstructor();
        } catch (Exception e) {
            e.printStackTrace();
        }

        List<FieldPlan> fields = new ArrayList<>();

        for (Field field : ReflectionHelper.getAllFields(type)) {
            String[] paths = getJsonPath(field.getAnnotations());

            if (paths != null) {
                field.setAccessible(true);
                fields.add(new FieldPlan(field, paths));
            }
        }

        return new ClassPlan(constructor, fields.toArray(new FieldPlan[0]));
    }

    private static String[] getJsonPath(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            if (annotation instanceof JsonPath) {
                return ((JsonPath) annotation).value();
            }
        }

        return null;
    }

    private Object parsePrimitive(JsonPrimitive jsonVal) {
        Object val;

        if (jsonVal.isNumber()) {
            if (jsonVal.toString().contains(".")) {
                val = jsonVal.getAsFloat(); // Float
            } else {
                val = jsonVal.getAsInt(); // Integer
            }
        } else if (jsonVal.isBoolean()) {
            val = jsonVal.getAsBoolean(); // Boolean
        } else {
            val = jsonVal.getAsString(); // String
        }

        return val;
    }

    /**
     * What is known about a model class: made once, used by all the threads.
     */
    private static final class ClassPlan {
        final Constructor<?> constructor;
        final FieldPlan[] fields;

        ClassPlan(Constructor<?> constructor, FieldPlan[] fields) {
            this.constructor = constructor;
            this.fields = fields;
        }
    }

    private static final class FieldPlan {
        final Field field;
        final String[] paths;
        /** Leading plain properties of each path: $.a.b[*].c gives a and b */
        final String[][] names;
        /** The path consists of the plain properties only: $.a.b.c */
        final boolean[] complete;
        final boolean isJsonPathObj;
        final Class<?> listType;

        FieldPlan(Field field, String[] paths) {
            this.field = field;
            this.paths = paths;
            this.names = new String[paths.length][];
            this.complete = new boolean[paths.length];

            for (int i = 0; i < paths.length; i++) {
                List<String> list = new ArrayList<>();
                complete[i] = splitPath(paths[i], list);
                names[i] = list.toArray(new String[0]);
            }

            this.isJsonPathObj = JsonPathObj.class.isAssignableFrom(field.getType());

            Class<?> generic = null;

            try {
                generic = ReflectionHelper.getGenericParamType(field);
            } catch (RuntimeException e) {
                // not a generic field: reported when the list is met
            }

            this.listType = generic;
        }

        /**
         * Takes the leading plain properties ($.a.b) of the path.
         *
         * @return true when the whole path is made of them
         */
        private static boolean splitPath(String path, List<String> names) {
            int length = path.length();

            if (length == 0 || path.charAt(0) != '$') {
                return false;
            }

            int i = 1;

            while (i < length) {
                // Only the '.name' goes on: '[', '..' and the like are left to JsonPath
                if (path.charAt(i) != '.' || i + 1 >= length) {
                    return false;
                }

                int start = i + 1;
                int end = start;

                while (end < length && isNameChar(path.charAt(end))) {
                    end++;
                }

                if (end == start) {
                    return false;
                }

                // A function, a wildcard and the like follows the name: not a plain property
                if (end < length && path.charAt(end) != '.' && path.charAt(end) != '[') {
                    return false;
                }

                names.add(path.substring(start, end));
                i = end;
            }

            return true;
        }

        private static boolean isNameChar(char c) {
            return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
        }
    }

    /**
     * The element being read. The JsonPath document is made on the first need only.
     */
    private static final class Source {
        final JsonElement json;
        private DocumentContext mDocument;

        Source(JsonElement json) {
            this.json = json;
        }

        DocumentContext document(ParseContext parser) {
            if (mDocument == null) {
                mDocument = parser.parse(json); // the parsed element as is, no string in between
            }

            return mDocument;
        }
    }
}
