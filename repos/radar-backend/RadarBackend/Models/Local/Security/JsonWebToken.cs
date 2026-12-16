namespace RadarBackend.Models.Local.Security
{
    public class JsonWebToken
    {
        public required string Token { get; set; }
        public required DateTime Expiry { get; set; }
    }
}
