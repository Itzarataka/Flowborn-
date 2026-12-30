cmake_minimum_required(VERSION 3.22.1)
project(flowborn_discord LANGUAGES CXX)

find_package(discord_partner_sdk REQUIRED CONFIG)

add_library(flowborn_discord SHARED discord_presence.cpp)
target_compile_features(flowborn_discord PRIVATE cxx_std_17)
find_library(log-lib log)
target_link_libraries(
    flowborn_discord
    PRIVATE
    discord_partner_sdk::discord_partner_sdk
    ${log-lib}
)
