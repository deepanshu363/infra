namespace RadarBackend.Security
{
    public interface IClaimHandler
    {
        int GetLoggedInUserId();
        string GetLoggedInUsername();
        string GetTokenId();
    }
}
