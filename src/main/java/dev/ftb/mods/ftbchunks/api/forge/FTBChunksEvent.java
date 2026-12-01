package dev.ftb.mods.ftbchunks.api.forge;

import cpw.mods.fml.common.eventhandler.Cancelable;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.event.ChunkChangeEvent;
import dev.ftb.mods.ftbchunks.api.event.CustomMinYEvent;
import dev.ftb.mods.ftblibrary.api.forge.FTBLibraryEvent.BaseEventWithData;

/// FTB Chunks' events on `MinecraftForge.EVENT_BUS` (upstream: `api.neoforge.FTBChunksEvent`, same names).
public class FTBChunksEvent {

    public static class RegisterCustomMinYCalculator extends BaseEventWithData<CustomMinYEvent.Data> {

        public RegisterCustomMinYCalculator(CustomMinYEvent.Data data) {
            super(data);
        }
    }

    public static class ChunkChange {

        /// Cancel it, or set a failed result, to stop the change.
        @Cancelable
        public static class Pre extends BaseEventWithData<ChunkChangeEvent.Pre.Data> {

            private ClaimResult result = ClaimResult.success();

            public Pre(ChunkChangeEvent.Pre.Data data) {
                super(data);
            }

            public void setResult(ClaimResult result) {
                this.result = result;

                if (!result.isSuccess()) {
                    setCanceled(true);
                }
            }

            public ClaimResult getClaimResult() {
                return result;
            }
        }

        public static class Post extends BaseEventWithData<ChunkChangeEvent.Post.Data> {

            public Post(ChunkChangeEvent.Post.Data data) {
                super(data);
            }
        }
    }
}
