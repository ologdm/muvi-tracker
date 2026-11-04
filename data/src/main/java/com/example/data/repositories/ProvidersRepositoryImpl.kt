package com.example.data.repositories

import com.example.data.api.TmdbApi
import com.example.data.dto.provider.MovieShowProvidersResponseDto
import com.example.domain.IoResponse
import com.example.domain.model.Provider
import com.example.domain.repo.ProvidersRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

@Singleton
class ProvidersRepositoryImpl @Inject constructor(
    val tmdbApi: TmdbApi
) : ProvidersRepository {


    override suspend fun getMovieProvidersOfCurrentRegion(movieId: Int): IoResponse<List<Provider>> {
        return try {
            val dto = tmdbApi.getMovieProviders(movieId)
            IoResponse.Success(getProvidersListOfCurrentRegion(dto))
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }
    }


    override suspend fun getShowProvidersOfCurrentRegion(showId: Int): IoResponse<List<Provider>> {
        return try {
            val dto = tmdbApi.getShowProviders(showId)
            IoResponse.Success(getProvidersListOfCurrentRegion(dto))
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }
    }


    override suspend fun getMovieProvidersOfAllRegions(
        movieId: Int
    ): IoResponse<Map<String, List<Provider>>> {
        return try {
            val dto = tmdbApi.getMovieProviders(movieId)
            IoResponse.Success(getProvidersListAllRegions(dto))
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }
    }


    override suspend fun getShowProvidersOfAllRegions(
        showId: Int
    ): IoResponse<Map<String, List<Provider>>> {
        return try {
            val dto = tmdbApi.getShowProviders(showId)
            IoResponse.Success(getProvidersListAllRegions(dto))
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }
    }


    //  TODO:GET ALL PROVIDERS GROUP BY COUNTRIES - OK
    // movie/ show hanno lo stesso blueprint di result -> MovieShowProvidersResponseDto
    private fun getProvidersListAllRegions(
        responseDto: MovieShowProvidersResponseDto
    ): Map<String, List<Provider>> {

        val regionProvidersDto = responseDto.results

        val resultMap =
            mutableMapOf<String, List<Provider>>()

        regionProvidersDto.forEach { (countryCode, regionProvidersDto) ->

            val countryNameTrans = Locale.Builder()
                .setRegion(countryCode).build().displayCountry

            // 1. sostituisco le key -> dto.key con Domain ProviderTypes
            val providersTypeMap = mapOf(
                DomainProviderTypes.BUY to regionProvidersDto.buy,
                DomainProviderTypes.STREAM to regionProvidersDto.flatrate,
                DomainProviderTypes.RENT to regionProvidersDto.rent,
                DomainProviderTypes.FREE to regionProvidersDto.free,
                DomainProviderTypes.ADS to regionProvidersDto.ads
            )

            // 2
            val providersTypeFlatList =
                providersTypeMap
                    .flatMap { (type, dtoList) ->
                        dtoList.map { dto ->
                            type to dto
                        }
                    }

            // 3. group by id - raggruppo tutti i provider con stesso id -> es: Prime (buy, rent)
            val groupProvidersByIdMap =
                providersTypeFlatList
                    .groupBy { (type, dto) ->
                        dto.providerId
                    }

            // 4. crea un provider nuovo per ognuno
            val providers =
                groupProvidersByIdMap
                    .map { (id, pairList) ->

                        val types =
                            pairList.joinToString(
                                separator = ", ",
                                transform = { (type, dto) ->
                                    type
                                })

                        // note: prendo il first, perché sono tutti uguali
                        val dto =
                            pairList.first().second     // FIXME: enhance

                        // 2. creo un provider per ogni entry
                        val result = Provider(
                            countryName = countryNameTrans,
                            id = id,
                            name = dto.providerName ?: "",
                            logoPath = dto.logoPath ?: "",
                            displayPriority = dto.displayPriority ?: 99, // vai in fondo
                            serviceType = types,
                            allProvidersLink = regionProvidersDto.link ?: ""
                        )
                        result
                    }
                    .sortedBy {
                        it.displayPriority
                    }

            // 5. aggiungi providers al paese
            resultMap[countryNameTrans] = providers

        }

        // -> Map <Country, List<Provider>>
        return resultMap.toSortedMap()
    }


    // TODO OK
    private fun getProvidersListOfCurrentRegion(
        responseDto: MovieShowProvidersResponseDto
    ): List<Provider> {

        val countryNameDeviceDefault =
            Locale.Builder()
                .setRegion(Locale.getDefault().country)
                .build()
                .displayCountry

        return getProvidersListAllRegions(responseDto)[countryNameDeviceDefault] ?: emptyList()
    }


}


// provvisoria
object DomainProviderTypes {
    var STREAM = "Streaming"
    var BUY = "Buy"
    var RENT = "Rent"
    var ADS = "With ads"
    var FREE = "Free"
}

// FIXME: capire dove spostare
//object ProviderTypes {
//    var STREAM = MyApp.appContext.getString(R.string.textProviderStream)
//    var BUY = MyApp.appContext.getString(R.string.textProviderBuy)
//    var RENT = MyApp.appContext.getString(R.string.textProviderRent)
//    var ADS = MyApp.appContext.getString(R.string.textProviderAds)
//    var FREE = MyApp.appContext.getString(R.string.textProviderFree)
//}
//


/*
            "buy"  - Buy
            "flatrate" - Streaming
            "rent" - Rent
            "free" - Free
            "ads" - Advertising
 */