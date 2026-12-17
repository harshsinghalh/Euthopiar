cmake_minimum_required(VERSION 3.21)
project(EuthopiarSQLite LANGUAGES C CXX)
find_package(JNI REQUIRED)
if(NOT SOURCE_DIR OR NOT OUTPUT_DIR)
    message(FATAL_ERROR "Run scripts/build-sqlite.py to verify the SQLite and AndroidX sources")
endif()
add_library(sqliteJni SHARED "${SOURCE_DIR}/sqlite3.c" "${SOURCE_DIR}/sqlite_bindings.cpp")
target_include_directories(sqliteJni PRIVATE "${SOURCE_DIR}" ${JNI_INCLUDE_DIRS})
target_compile_features(sqliteJni PRIVATE cxx_std_17)
target_compile_definitions(sqliteJni PRIVATE
    SQLITE_DEFAULT_AUTOVACUUM=1 SQLITE_DEFAULT_MEMSTATUS=0 SQLITE_DEFAULT_WAL_SYNCHRONOUS=1
    SQLITE_ENABLE_COLUMN_METADATA SQLITE_ENABLE_FTS3 SQLITE_ENABLE_FTS3_PARENTHESIS
    SQLITE_ENABLE_FTS4 SQLITE_ENABLE_FTS5 SQLITE_ENABLE_JSON1 SQLITE_ENABLE_MATH_FUNCTIONS
    SQLITE_ENABLE_NORMALIZE SQLITE_ENABLE_RTREE SQLITE_ENABLE_STAT4 SQLITE_HAVE_ISNAN
    SQLITE_OMIT_BUILTIN_TEST SQLITE_OMIT_DEPRECATED SQLITE_OMIT_PROGRESS_CALLBACK
    SQLITE_OMIT_SHARED_CACHE SQLITE_SECURE_DELETE SQLITE_TEMP_STORE=3 SQLITE_THREADSAFE=2)
set_target_properties(sqliteJni PROPERTIES
    LIBRARY_OUTPUT_DIRECTORY "${OUTPUT_DIR}"
    RUNTIME_OUTPUT_DIRECTORY_RELEASE "${OUTPUT_DIR}")
if(MSVC)
    set_property(TARGET sqliteJni PROPERTY MSVC_RUNTIME_LIBRARY MultiThreaded)
    target_compile_definitions(sqliteJni PRIVATE _JNI_IMPLEMENTATION_)
    target_link_options(sqliteJni PRIVATE /DYNAMICBASE /NXCOMPAT /Brepro)
else()
    target_link_libraries(sqliteJni PRIVATE m ${CMAKE_DL_LIBS})
    target_link_options(sqliteJni PRIVATE -Wl,-z,relro,-z,now,-z,noexecstack)
endif()
