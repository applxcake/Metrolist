package android.net;

import android.os.Parcel;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.List;

/** Minimal Uri implementation for local JVM tests where android.jar methods are stubs. */
public final class TestUri extends Uri {
    private TestUri() {}

    public static Uri create() {
        return new TestUri();
    }

    @Override public Builder buildUpon() { throw new UnsupportedOperationException(); }
    @Override public String getAuthority() { return "video"; }
    @Override public String getEncodedAuthority() { return "video"; }
    @Override public String getEncodedFragment() { return null; }
    @Override public String getEncodedPath() { return ""; }
    @Override public String getEncodedQuery() { return null; }
    @Override public String getEncodedSchemeSpecificPart() { return "//video"; }
    @Override public String getEncodedUserInfo() { return null; }
    @Override public String getFragment() { return null; }
    @Override public String getHost() { return "video"; }
    @Override public String getLastPathSegment() { return null; }
    @Override public String getPath() { return ""; }
    @Override public List<String> getPathSegments() { return Collections.emptyList(); }
    @Override public int getPort() { return -1; }
    @Override public String getQuery() { return null; }
    @Override public String getScheme() { return "metrolist"; }
    @Override public String getSchemeSpecificPart() { return "//video"; }
    @Override public String getUserInfo() { return null; }
    @Override public boolean isHierarchical() { return true; }
    @Override public boolean isRelative() { return false; }
    @NonNull
    @Override public String toString() { return "metrolist://video"; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(@NonNull Parcel parcel, int flags) {}
}
