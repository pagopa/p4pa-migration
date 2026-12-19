package it.gov.pagopa.pu.migration.wf.service.ingestion.debtposition;

import com.opencsv.bean.StatefulBeanToCsv;
import com.opencsv.exceptions.CsvException;
import it.gov.pagopa.pu.migration.model.Uploads;
import it.gov.pagopa.pu.migration.service.file.CsvService;
import it.gov.pagopa.pu.migration.service.file.FileArchiverService;
import it.gov.pagopa.pu.migration.service.file.FileStorerService;
import it.gov.pagopa.pu.migration.wf.dto.debtposition.DebtPositionErrorDTO;
import it.gov.pagopa.pu.migration.wf.dto.debtposition.DebtPositionMigrationFileResult;
import it.gov.pagopa.pu.migration.wf.dto.debtposition.InstallmentIngestionFlowFileDTO;
import it.gov.pagopa.pu.migration.wf.service.ingestion.ErrorArchiverService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BiFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebtPositionProcessingServiceTest {

  @Mock
  private DebtPositionErrorsArchiverService errorsArchiverServiceMock;
  @Mock
  private CsvService csvServiceMock;
  @Mock
  private ErrorArchiverService<DebtPositionErrorDTO> errorArchiverServiceMock;

  private DebtPositionProcessingService service;

  @BeforeEach
  void setUp() {
    service = new DebtPositionProcessingService(
      errorArchiverServiceMock,
      csvServiceMock,
      errorsArchiverServiceMock
    );
  }

  @AfterEach
  void verifyNoMoreInteractions() {
    Mockito.verifyNoMoreInteractions(errorsArchiverServiceMock, csvServiceMock);
  }

  @Test
  void processDebtPositionFileReturnsResultFromCsvService() throws Exception {
    Path tempDir = Files.createTempDirectory("debtposition-test-dir-");
    Path file = Files.createFile(tempDir.resolve("debtposition-test-1_4.csv"));
    try {
      List<InstallmentIngestionFlowFileDTO> dtos = new ArrayList<>();
      InstallmentIngestionFlowFileDTO validDto = new InstallmentIngestionFlowFileDTO();
      validDto.setIuv("IUV123");
      dtos.add(validDto);
      when(csvServiceMock.readCsv(eq(file), eq(InstallmentIngestionFlowFileDTO.class), any())).then(invocationOnMock -> {
        BiFunction<Iterator<InstallmentIngestionFlowFileDTO>, List<CsvException>, ?> consumer = invocationOnMock.getArgument(2);
        consumer.apply(dtos.iterator(), new ArrayList<>());
        return null;
      });
      when(csvServiceMock.createCsvWriter(any(), any(), any())).thenReturn(mock(StatefulBeanToCsv.class));
      DebtPositionMigrationFileResult result = service.processDebtPositionFile(file, mock(Uploads.class), new ArrayList<>());
      assertNotNull(result);
      assertThat(result.getParsedFiles()).isNotEmpty();
      assertThat(result.getNumCorrectlyProcessedRows()).isGreaterThanOrEqualTo(0);
      assertThat(result.getNumTotalRows()).isGreaterThanOrEqualTo(0);
      verify(csvServiceMock).readCsv(eq(file), eq(InstallmentIngestionFlowFileDTO.class), any());
      verify(csvServiceMock).createCsvWriter(any(), any(), any());
    } finally {
      Files.deleteIfExists(file);
      try (var filesStream = Files.list(tempDir)) {
        filesStream.forEach(f -> {
          try {
            Files.deleteIfExists(f);
          } catch (Exception ignored) {
            // Ignore exceptions during cleanup
          }
        });
      }
      Files.deleteIfExists(tempDir);
    }
  }



  @Test
  void readAndParseRows_handlesNullErrorList(@TempDir Path tempDir) throws IOException {
        Path file = Files.createFile(tempDir.resolve("debtposition-test-1_4.csv"));
        try {
            List<InstallmentIngestionFlowFileDTO> dtos = new ArrayList<>();
            InstallmentIngestionFlowFileDTO validDto = new InstallmentIngestionFlowFileDTO();
            validDto.setIuv("IUV123");
            dtos.add(validDto);
            when(csvServiceMock.readCsv(eq(file), eq(InstallmentIngestionFlowFileDTO.class), any())).thenAnswer(invocation -> {
                BiFunction<Iterator<InstallmentIngestionFlowFileDTO>, List<CsvException>, Object> processor = invocation.getArgument(2);
                return processor.apply(dtos.iterator(), new ArrayList<>());
            });
            when(csvServiceMock.createCsvWriter(any(), any(), any())).thenReturn(mock(StatefulBeanToCsv.class));
            DebtPositionMigrationFileResult result = service.processDebtPositionFile(file, mock(Uploads.class), new ArrayList<>());
            assertNotNull(result);
            assertThat(result.getParsedFiles()).isNotEmpty();
            assertThat(result.getNumCorrectlyProcessedRows()).isGreaterThanOrEqualTo(0);
            assertThat(result.getNumTotalRows()).isGreaterThanOrEqualTo(0);
            verify(csvServiceMock).readCsv(eq(file), eq(InstallmentIngestionFlowFileDTO.class), any());
            verify(csvServiceMock).createCsvWriter(any(), any(), any());
        } finally {
            Files.deleteIfExists(file);
        }
    }

  @Test
  void readerAndRowErrorsAreAccumulatedAcrossFiles(@TempDir Path directory) throws IOException {
    Path first = Files.createFile(directory.resolve("ipa-first-1_4.csv"));
    Path second = Files.createFile(directory.resolve("ipa-second-1_4.csv"));
    List<DebtPositionErrorDTO> allErrors = new ArrayList<>();
    List<List<String[]>> archivedRows = new ArrayList<>();
    CsvException exception = new CsvException("invalid row");
    exception.setLineNumber(3L);
    InstallmentIngestionFlowFileDTO invalidRow = new InstallmentIngestionFlowFileDTO();
    invalidRow.setIud("IUD-2");
    invalidRow.setOrgFiscalCodeSecondario("one");
    invalidRow.setOrgFiscalCode2("two");

    when(csvServiceMock.createCsvWriter(any(), any(), any())).thenReturn(mock(StatefulBeanToCsv.class));
    when(csvServiceMock.readCsv(any(), eq(InstallmentIngestionFlowFileDTO.class), any())).thenAnswer(invocation -> {
      Path file = invocation.getArgument(0);
      BiFunction<Iterator<InstallmentIngestionFlowFileDTO>, List<CsvException>, Object> callback = invocation.getArgument(2);
      return file.equals(first)
        ? callback.apply(List.<InstallmentIngestionFlowFileDTO>of().iterator(), List.of(exception))
        : callback.apply(List.of(invalidRow).iterator(), List.of());
    });
    DebtPositionErrorsArchiverService archiver = new DebtPositionErrorsArchiverService(
      mock(FileStorerService.class), mock(FileArchiverService.class), csvServiceMock);
    service = new DebtPositionProcessingService(archiver, csvServiceMock, archiver);
    doAnswer(invocation -> {
      List<String[]> rows = invocation.getArgument(2);
      archivedRows.add(List.copyOf(rows));
      return null;
    }).when(csvServiceMock).createCsv(any(), anyList(), anyList());

    Uploads upload = Uploads.builder().fileName("archive.zip").build();
    DebtPositionMigrationFileResult firstResult = service.processDebtPositionFile(first, upload, allErrors);
    DebtPositionMigrationFileResult secondResult = service.processDebtPositionFile(second, upload, allErrors);

    assertEquals(1, firstResult.getNumTotalRows());
    assertEquals(1, secondResult.getNumTotalRows());
    assertEquals(2, allErrors.size());
    assertEquals(2, archivedRows.size());
    assertEquals(1, archivedRows.get(0).size());
    assertEquals(2, archivedRows.get(1).size());
    assertArrayEquals(new String[]{"archive.zip", null, null, "3", "READER_EXCEPTION", "invalid row"},
      archivedRows.get(0).getFirst());
    assertArrayEquals(new String[]{"archive.zip", null, null, "3", "READER_EXCEPTION", "invalid row"},
      archivedRows.get(1).getFirst());
    assertArrayEquals(new String[]{null, null, "IUD-2", "1", "DTO_DIFFERENT_VALUE",
      "OrgFiscalCodeSecondario and OrgFiscalCode2 have not the same value"}, archivedRows.get(1).get(1));
    verify(csvServiceMock, times(2)).readCsv(any(), eq(InstallmentIngestionFlowFileDTO.class), any());
    verify(csvServiceMock, times(2)).createCsvWriter(any(), any(), any());
    verify(csvServiceMock, times(2)).createCsv(any(), anyList(), anyList());
  }



  @Test
  void validatorSetsDefaultValuesForNullFields() {
    InstallmentIngestionFlowFileDTO dto = new InstallmentIngestionFlowFileDTO();
    dto.setFlagMultiBeneficiary(null);
    dto.setNumberBeneficiary(null);
    InstallmentIngestionFlowFileRequiredFieldsValidator.setDefaultValues(dto);
    assertThat(dto.getFlagMultiBeneficiary()).isEqualTo("false");
    assertThat(dto.getNumberBeneficiary()).isEqualTo("1");
  }

  @Test
  void consumeRow_whenOrgFiscalCodeSecondarioAndOrgFiscalCode2Different_addsErrorAndReturnsFalse() {
        InstallmentIngestionFlowFileDTO dto = new InstallmentIngestionFlowFileDTO();
        dto.setOrgFiscalCodeSecondario("CF2");
        dto.setOrgFiscalCode2("DIFFERENT_CF2");
        dto.setIud("IUD-7");
        DebtPositionMigrationFileResult migrationFileResult = DebtPositionMigrationFileResult.builder().lastCsvWriter(mock(StatefulBeanToCsv.class)).build();
        List<DebtPositionErrorDTO> errorList = new ArrayList<>();
        Uploads uploads = mock(Uploads.class);
        long lineNumber = 7L;

        boolean result = service.consumeRow(lineNumber, dto, migrationFileResult, errorList, uploads);

        assertFalse(result);
        assertEquals(1, errorList.size());
        DebtPositionErrorDTO error = errorList.get(0);
        assertEquals("DTO_DIFFERENT_VALUE", error.getErrorCode());
        assertEquals("OrgFiscalCodeSecondario and OrgFiscalCode2 have not the same value", error.getErrorMessage());
        assertEquals(lineNumber, error.getRowNumber());
        assertEquals("IUD-7", error.getIud());
    }

  @Test
    void consumeRow_missingWriterPreservesIud() {
      InstallmentIngestionFlowFileDTO dto = new InstallmentIngestionFlowFileDTO();
      dto.setIud("IUD-9");
      DebtPositionMigrationFileResult result = DebtPositionMigrationFileResult.builder().build();
      List<DebtPositionErrorDTO> errors = new ArrayList<>();

      assertFalse(service.consumeRow(9L, dto, result, errors, Uploads.builder().fileName("archive.zip").build()));
      assertEquals(1, errors.size());
      DebtPositionErrorDTO error = errors.getFirst();
      assertNull(error.getFileName());
      assertEquals(9L, error.getRowNumber());
      assertEquals("CSV_WRITER_NULL", error.getErrorCode());
      assertEquals("CsvWriter not initialized", error.getErrorMessage());
      assertEquals("IUD-9", error.getIud());
      assertNull(result.getNumCorrectlyProcessedRows());
    }

    @Test
  void consumeRow_writeFailurePreservesIud() throws Exception {
    InstallmentIngestionFlowFileDTO dto = new InstallmentIngestionFlowFileDTO();
    dto.setIud("IUD-8");
    StatefulBeanToCsv<InstallmentIngestionFlowFileDTO> writer = mock(StatefulBeanToCsv.class);
    doThrow(new IllegalStateException("write failed")).when(writer).write(dto);
    DebtPositionMigrationFileResult result = DebtPositionMigrationFileResult.builder().lastCsvWriter(writer).build();
    List<DebtPositionErrorDTO> errors = new ArrayList<>();

    assertFalse(service.consumeRow(8L, dto, result, errors, Uploads.builder().fileName("archive.zip").build()));
    assertEquals("CSV_WRITE_ERROR", errors.getFirst().getErrorCode());
    assertEquals("IUD-8", errors.getFirst().getIud());
  }

  @Test
  void processDebtPositionFile_withFileNameNotMatchingRegex_shouldReturnErrorResult() throws Exception {
    Path tempDir = Files.createTempDirectory("debtposition-test-dir-");
    Path file = tempDir.resolve("incorrect file name 1_4.csv");
    Files.createFile(file);
    try {
      DebtPositionMigrationFileResult result = service.processDebtPositionFile(file, mock(Uploads.class), new ArrayList<>());
      assertNotNull(result);
      assertThat(result.getErrorDescription()).isNotNull();
      assertThat(result.getErrorDescription()).contains("Incorrect file name format");
      verify(csvServiceMock, never()).createCsvWriter(any(), any(), any());
      verify(csvServiceMock, never()).readCsv(any(), any(), any());
    } finally {
      Files.deleteIfExists(file);
      Files.deleteIfExists(tempDir);
    }
  }

}
