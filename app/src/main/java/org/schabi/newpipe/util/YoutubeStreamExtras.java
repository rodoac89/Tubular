package org.schabi.newpipe.util;

import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.returnyoutubedislike.ReturnYouTubeDislikeInfo;
import org.schabi.newpipe.extractor.sponsorblock.SponsorBlockSegment;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SponsorBlock segments and Return YouTube Dislike stats used to live on
 * {@link StreamInfo} in Tubular's extractor fork. Upstream NewPipeExtractor does not
 * have those fields, so they are kept beside the stream, keyed by its URL.
 */
public final class YoutubeStreamExtras {
    private static final ConcurrentHashMap<String, Entry> BY_URL = new ConcurrentHashMap<>();

    private YoutubeStreamExtras() {
    }

    public static SponsorBlockSegment[] getSponsorBlockSegments(final StreamInfo info) {
        final Entry entry = BY_URL.get(info.getUrl());
        if (entry == null) {
            return new SponsorBlockSegment[0];
        }
        synchronized (entry) {
            return entry.segments.toArray(new SponsorBlockSegment[0]);
        }
    }

    public static void setSponsorBlockSegments(final StreamInfo info,
                                               final SponsorBlockSegment[] sponsorBlockSegments) {
        final Entry entry = entryFor(info);
        synchronized (entry) {
            entry.segments.clear();
            if (sponsorBlockSegments == null) {
                return;
            }
            for (final SponsorBlockSegment segment : sponsorBlockSegments) {
                segment.chain.clear();
            }

            // assume all segments are in chronological order
            int i = 0;
            while (i < sponsorBlockSegments.length) {
                final List<SponsorBlockSegment> chain = new ArrayList<>();
                chain.add(sponsorBlockSegments[i]);

                for (int j = i + 1; j < sponsorBlockSegments.length; j++) {
                    final SponsorBlockSegment previous = chain.get(chain.size() - 1);
                    if (sponsorBlockSegments[j].startTime < previous.endTime + 1000) {
                        chain.add(sponsorBlockSegments[j]);
                    } else {
                        for (final SponsorBlockSegment segment : chain) {
                            segment.chain.addAll(chain);
                        }
                        break;
                    }
                }
                i += chain.size();
            }

            Collections.addAll(entry.segments, sponsorBlockSegments);
        }
    }

    public static void addSponsorBlockSegment(final StreamInfo info,
                                              final SponsorBlockSegment sponsorBlockSegment) {
        final Entry entry = entryFor(info);
        synchronized (entry) {
            entry.segments.add(sponsorBlockSegment);
        }
    }

    public static void removeSponsorBlockSegment(final StreamInfo info, final String uuid) {
        final Entry entry = BY_URL.get(info.getUrl());
        if (entry == null) {
            return;
        }
        synchronized (entry) {
            SponsorBlockSegment target = null;
            for (final SponsorBlockSegment segment : entry.segments) {
                if (segment.uuid.equals(uuid)) {
                    target = segment;
                    break;
                }
            }
            if (target != null) {
                entry.segments.remove(target);
            }
        }
    }

    @Nullable
    public static ReturnYouTubeDislikeInfo getRydInfo(final StreamInfo info) {
        final Entry entry = BY_URL.get(info.getUrl());
        if (entry == null) {
            return null;
        }
        synchronized (entry) {
            return entry.rydInfo;
        }
    }

    public static void setRydInfo(final StreamInfo info,
                                  @Nullable final ReturnYouTubeDislikeInfo rydInfo) {
        final Entry entry = entryFor(info);
        synchronized (entry) {
            entry.rydInfo = rydInfo;
        }
    }

    private static Entry entryFor(final StreamInfo info) {
        return BY_URL.computeIfAbsent(info.getUrl(), key -> new Entry());
    }

    private static final class Entry {
        private final List<SponsorBlockSegment> segments = new ArrayList<>();
        @Nullable private ReturnYouTubeDislikeInfo rydInfo;
    }
}
