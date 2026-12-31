#include <jni.h>
#include <android/log.h>

#include <cstddef>
#include <cstdint>
#include <memory>
#include <string>
#include <utility>

#define DISCORDPP_IMPLEMENTATION
#include <discordpp.h>

namespace {

constexpr char kLogTag[] = "FlowbornDiscord";
constexpr char kLogoUrl[] =
    "https://raw.githubusercontent.com/Itzarataka/Flowborn-/main/docs/flowborn-discord-logo.png";
constexpr char kLogoText[] = "Flowborn";
constexpr char kWebsiteUrl[] = "https://github.com/Itzarataka/Flowborn-";

std::unique_ptr<discordpp::Client> client;
bool hasApplicationId = false;
std::string currentDetails = "Browsing Flowborn";
std::string currentState;

std::string fromJavaString(JNIEnv* env, jstring value) {
    if (value == nullptr) {
        return {};
    }

    const jsize length = env->GetStringLength(value);
    const jchar* chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) {
        return {};
    }

    std::string result;
    result.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t codePoint = chars[i];
        if (codePoint >= 0xD800 && codePoint <= 0xDBFF) {
            if (i + 1 < length && chars[i + 1] >= 0xDC00 && chars[i + 1] <= 0xDFFF) {
                codePoint = 0x10000 + ((codePoint - 0xD800) << 10) + (chars[++i] - 0xDC00);
            } else {
                codePoint = 0xFFFD;
            }
        } else if (codePoint >= 0xDC00 && codePoint <= 0xDFFF) {
            codePoint = 0xFFFD;
        }

        if (codePoint <= 0x7F) {
            result.push_back(static_cast<char>(codePoint));
        } else if (codePoint <= 0x7FF) {
            result.push_back(static_cast<char>(0xC0 | (codePoint >> 6)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
        } else if (codePoint <= 0xFFFF) {
            result.push_back(static_cast<char>(0xE0 | (codePoint >> 12)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
        } else {
            result.push_back(static_cast<char>(0xF0 | (codePoint >> 18)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 12) & 0x3F)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
        }
    }

    env->ReleaseStringChars(value, chars);
    return result;
}

std::string truncateUtf8(const std::string& value, size_t maxCodePoints) {
    size_t index = 0;
    size_t count = 0;
    while (index < value.size() && count < maxCodePoints) {
        const unsigned char lead = static_cast<unsigned char>(value[index]);
        const size_t width = lead < 0x80 ? 1 : (lead & 0xE0) == 0xC0 ? 2 :
            (lead & 0xF0) == 0xE0 ? 3 : (lead & 0xF8) == 0xF0 ? 4 : 1;
        if (index + width > value.size()) {
            break;
        }
        index += width;
        ++count;
    }
    return value.substr(0, index);
}

size_t utf8CodePointCount(const std::string& value) {
    size_t index = 0;
    size_t count = 0;
    while (index < value.size()) {
        const unsigned char lead = static_cast<unsigned char>(value[index]);
        const size_t width = lead < 0x80 ? 1 : (lead & 0xE0) == 0xC0 ? 2 :
            (lead & 0xF0) == 0xE0 ? 3 : (lead & 0xF8) == 0xF0 ? 4 : 1;
        if (index + width > value.size()) {
            break;
        }
        index += width;
        ++count;
    }
    return count;
}

void updateRichPresence() {
    if (client == nullptr || !hasApplicationId) {
        return;
    }

    discordpp::Activity activity{};
    activity.SetType(discordpp::ActivityTypes::Watching);
    activity.SetStatusDisplayType(discordpp::StatusDisplayTypes::Details);

    const std::string details = truncateUtf8(currentDetails, 128);
    if (utf8CodePointCount(details) >= 2) {
        activity.SetDetails(details);
    }

    const std::string state = truncateUtf8(currentState, 128);
    if (utf8CodePointCount(state) >= 2) {
        activity.SetState(state);
    }

    discordpp::ActivityAssets assets{};
    assets.SetLargeImage(std::string(kLogoUrl));
    assets.SetLargeText(std::string(kLogoText));
    assets.SetLargeUrl(std::string(kWebsiteUrl));
    activity.SetAssets(std::move(assets));

    client->UpdateRichPresence(std::move(activity), [](discordpp::ClientResult result) {
        if (result.Successful()) {
            __android_log_print(ANDROID_LOG_INFO, kLogTag, "Presence updated");
        } else {
            const std::string message = result.ToString();
            __android_log_print(ANDROID_LOG_WARN, kLogTag, "Presence update failed: %s", message.c_str());
        }
    });
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_eu_kanade_tachiyomi_data_discord_DiscordPresenceManager_nativeStart(
    JNIEnv*, jobject, jlong applicationId) {
    if (applicationId <= 0) {
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Discord application ID is invalid");
        return;
    }

    if (client == nullptr) {
        client = std::make_unique<discordpp::Client>();
        client->SetStatusChangedCallback([](auto status, auto error, auto detail) {
            __android_log_print(
                static_cast<int>(error) == 0 ? ANDROID_LOG_INFO : ANDROID_LOG_WARN,
                kLogTag,
                "Discord client status=%d error=%d detail=%d",
                static_cast<int>(status),
                static_cast<int>(error),
                static_cast<int>(detail));
        });
    }

    // Rich Presence on Android can publish through direct RPC without an
    // authenticated client; setting the application ID is all it needs.
    client->SetApplicationId(static_cast<uint64_t>(applicationId));
    hasApplicationId = true;
    __android_log_print(ANDROID_LOG_INFO, kLogTag, "Rich Presence ready for application %llu",
                        static_cast<unsigned long long>(applicationId));
}

extern "C" JNIEXPORT void JNICALL
Java_eu_kanade_tachiyomi_data_discord_DiscordPresenceManager_nativeUpdatePresence(
    JNIEnv* env, jobject, jstring details, jstring state) {
    currentDetails = fromJavaString(env, details);
    currentState = fromJavaString(env, state);
    updateRichPresence();
}

extern "C" JNIEXPORT void JNICALL
Java_eu_kanade_tachiyomi_data_discord_DiscordPresenceManager_nativeRunCallbacks(
    JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_eu_kanade_tachiyomi_data_discord_DiscordPresenceManager_nativeIsDisconnected(
    JNIEnv*, jobject) {
    return client == nullptr || client->GetStatus() == discordpp::Client::Status::Disconnected;
}

extern "C" JNIEXPORT void JNICALL
Java_eu_kanade_tachiyomi_data_discord_DiscordPresenceManager_nativeStop(
    JNIEnv*, jobject) {
    if (client != nullptr) {
        if (hasApplicationId) {
            client->ClearRichPresence();
        }
        if (client->GetStatus() != discordpp::Client::Status::Disconnected) {
            client->Disconnect();
        }
    }
    hasApplicationId = false;
    __android_log_print(ANDROID_LOG_INFO, kLogTag, "Rich Presence stopped");
}
