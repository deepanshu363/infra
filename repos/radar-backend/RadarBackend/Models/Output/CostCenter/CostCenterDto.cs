namespace RadarBackend.Models.Output.CostCenter
{
    public class CostCenterDto
    {
        public string CostCenter { get; }
        public string? BusinessGroup { get; }
        public string? BusinessUnit { get; }

        public CostCenterDto(string costCenter, string? businessGroup, string? businessUnit)
        {
            CostCenter = costCenter;
            BusinessGroup = businessGroup;
            BusinessUnit = businessUnit;
        }
    }
}
