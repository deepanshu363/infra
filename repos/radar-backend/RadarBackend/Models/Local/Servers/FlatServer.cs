using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Servers
{
    public class FlatServer
    {
        public Product Product { get; set; }
        public Server Server { get; set; }
        public ServerStatus Status { get; set; }
        public ServerLogging Log { get; set; }
    }
}
