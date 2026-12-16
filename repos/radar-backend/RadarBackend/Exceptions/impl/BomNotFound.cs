namespace RadarBackend.Exceptions.impl
{
    public class BomNotFoundException : NotFoundException
    {
        public BomNotFoundException(int buildRecordId)
            : base($"BOM record not found for the build with id '{buildRecordId}'.") { }
    }
}
