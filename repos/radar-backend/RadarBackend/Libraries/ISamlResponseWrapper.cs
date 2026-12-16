namespace RadarBackend.Libraries
{
    public interface ISamlResponseWrapper
    {
        void InitResponse(string cert, string samlResponse);
        string GetNameID();
        string GetUsername();
        string GetWWID();
        string GetCostCenter();
        string GetBusinessGroup();
        string GetBusinessUnit();
        bool IsValid();
    }
}
