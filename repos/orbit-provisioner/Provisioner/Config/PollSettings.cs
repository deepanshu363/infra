using Google.Api.Gax;
using Google.Cloud.Compute.V1;
using Grpc.Core;
using Provisioner.Models;

namespace Provisioner.Config
{
    public class Polling
    {
        public static PollSettings TEN_MINUTES = new(
            Expiration.FromTimeout(TimeSpan.FromSeconds(600)),
            TimeSpan.FromSeconds(10)
        );
    }
}
