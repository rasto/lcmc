# Distribution lookup compatibility

Run `mvn -Dtest=DistributionCompatibilityTest test` before and after replacing
the configuration loader. The tests resolve values through DistributionDetector.
They never execute the command strings. If its public API changes, adapt the
test's lookup calls and keep these expected values independent of the new loader.

These UTF-8 properties files capture the original DistResource bundles as of
70d1813f. Each file contains only keys defined locally, with duplicate keys
resolved as they were at runtime. Start with defaults, then apply the distribution
and release overrides. For example, redhatenterpriseas_4_0 inherits directly
from redhatenterpriseas. It does not inherit from redhatenterpriseas_4.

Each profiles.csv row supplies a distribution, a reported release, and the
expected release identifier. The unknown rows test fallback. List keys use
zero-based indices in order. Preserve whitespace, including escaped trailing
spaces, placeholders and command separators. Review intentional configuration
changes in the corresponding fixtures instead of regenerating them from the
replacement loader.

The snapshots describe existing behavior, including quirks. For example,
openSUSE 11.3 resolves Corosync.stopCorosync to a start command, and openSUSE 15
reports the openSUSE 13.1 Support value. Review those separately from migration.
