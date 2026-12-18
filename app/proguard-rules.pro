# ScrollBreaker relies on the consumer ProGuard rules shipped by AndroidX, Room,
# DataStore and Compose. Manifest components (services, receivers, activity) are
# kept automatically by R8, and Room's generated implementations are statically
# referenced by the generated database class.
#
# Nothing app-specific is reflected at runtime, so no extra keep rules are needed.
