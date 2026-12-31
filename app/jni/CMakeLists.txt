cmake_minimum_required(VERSION 3.22 FATAL_ERROR)

project(Flowborn LANGUAGES C CXX)

find_package(discord_partner_sdk REQUIRED CONFIG)

add_library(flowborn_discord SHARED ../src/main/cpp/discord_presence.cpp)
target_compile_features(flowborn_discord PRIVATE cxx_std_17)
find_library(log-lib log)
target_link_libraries(
    flowborn_discord
    PRIVATE
    discord_partner_sdk::discord_partner_sdk
    ${log-lib}
)

set(KAD_STATIC ON)
set(KAD_LIBRARY ON)
set(KAD_LTO ON)
set(KAD_CAPTURE OFF)

add_subdirectory(
	"${CMAKE_CURRENT_SOURCE_DIR}/../../submodules/kad"
	"${CMAKE_CURRENT_BINARY_DIR}/kad"
)

set(FLARE_LIBRARY ON)
set(FLARE_LTO ON)

add_subdirectory(
	"${CMAKE_CURRENT_SOURCE_DIR}/../../submodules/flare"
	"${CMAKE_CURRENT_BINARY_DIR}/flare"
)
