package com.example.data.repositories

import com.example.data.api.OmdbApi
import com.example.data.api.TmdbApi
import com.example.data.api.TraktApi
import com.example.data.database.MyDatabase
import com.example.data.database.entities.MovieEntity
import com.example.data.database.entities.toDomain
import com.example.data.dto.movie.detail.mergeMoviesDtoToEntity
import com.example.data.dto.movie.toDomain
import com.example.data.dto.person.toDomain
import com.example.data.dto.provider.MovieShowProvidersResponseDto
import com.example.data.utils.mapToIoResponse
import com.example.data.utils.storeFactory
import com.example.domain.model.CastAndCrew
import com.example.domain.model.Ids
import com.example.domain.model.Movie
import com.example.domain.model.Provider
import com.example.domain.model.base.MovieBase
import com.example.domain.repo.DetailMovieRepository
import com.example.domain.IoResponse
import com.example.domain.map
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.mobilenativefoundation.store.store5.StoreReadRequest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.joinToString
import kotlin.collections.map
import kotlin.collections.sortedBy
import kotlin.coroutines.cancellation.CancellationException


@Singleton
class DetailMovieRepositoryImpl @Inject constructor(
    private val traktApi: TraktApi,
    private val tmdbApi: TmdbApi,
    private val omdbApi: OmdbApi,
    database: MyDatabase
) : DetailMovieRepository {

    private val detailTraktDao = database.movieDao()
    private val prefsMoviesDao = database.prefsMovieDao()

    /**
     * Nel Fetcher, il tipo di ritorno di `DetailMovieTmdbDto` è nullable.
     * Il Fetcher deve lanciare un'eccezione solo se l'intero processo di fetch fallisce.
     * Per evitare che un errore nel recupero da TMDB causi un `FetcherResult.Error.Exception(ex)` sullo Store,
     * utilizziamo un blocco try-catch e restituiamo `null` in caso di eccezione gestita.
     *
     * Nota: bisogna gestire correttamente anche le eccezioni di tipo `CancellationException`,
     */
    private val store = storeFactory<Ids, MovieEntity, Movie>(
        fetcher = { movieIds ->
            // NOTE: supervisorScope not needed — Trakt is mandatory, TMDB is just a best-effort enrichment.
            coroutineScope {
                // 1° chiamata async
                val traktDtoDeferred = async { traktApi.getMovieDetail(movieIds.trakt) }
                // 2° chiamata async
                val tmdbDtoDeferred = async {
                    try { // try/catch necessario per evitare che l'eccezione mi blocchi la coroutine padre!!
                        tmdbApi.getMovieDto(movieIds.tmdb)
                    } catch (ex: CancellationException) {
                        throw ex // deve propagare le cancellation
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null // fallback: ritorna null se qualsiasi altra eccezione
                    }
                }
                // RELEASE 1.2.0  - other ratings - Imdb, Metacritic, Rotten Tomatoes
                val omdbDeferred = async {
                    try {
                        omdbApi.getData(movieIds.imdb)
                    } catch (ex: CancellationException) {
                        throw ex // deve propagare le cancellation
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null
                    }
                }

                val traktDto = traktDtoDeferred.await()
                val tmdbDto = tmdbDtoDeferred.await()
                val omdbDto = omdbDeferred.await() // 1.2.0 solo ratings

                mergeMoviesDtoToEntity(traktDto, tmdbDto, omdbDto) // ritorna entity
            }
        },
        reader = { movieIds ->
            combineWithPrefsAndMapToDomainAsFlow(movieIds.trakt)
        },
        writer = { _, movieEntity ->
            detailTraktDao.insertSingle(movieEntity)
        }
    )


    private fun combineWithPrefsAndMapToDomainAsFlow(movieId: Int): Flow<Movie?> {
        val prefsListFlow = prefsMoviesDao.readAll()
        return detailTraktDao.readSingleFlow(movieId)
            .combine(prefsListFlow) { movieEntity, prefsList ->
                val prefsEntity = prefsList.find { entity ->
                    entity.traktId == movieId
                }
                movieEntity?.toDomain(prefsEntity)
            }
    }


    // CONTRACT METHODS ###########################################################

    override fun getSingleDetailMovieFlow(movieIds: Ids): Flow<IoResponse<Movie>> {
        // FIXME: fixed con idsData,
//        val idsData = Ids(
//            trakt = movieIds.trakt,
//            tmdb = movieIds.tmdb,
//            imdb = movieIds.imdb,
//            slug = movieIds.slug
//        )
        return store.stream(StoreReadRequest.cached(key = movieIds, refresh = true))
            .mapToIoResponse()
    }


    // RELATED MOVIES ------------------------------------------------------------------------------
    override suspend fun getRelatedMovies(movieId: Int): IoResponse<List<MovieBase>> {
        return try {
            // map: movie base -> movie base dto
            IoResponse.Success(traktApi.getMovieRelatedMovies(movieId))
                .map { dtos ->
                    dtos.map { dto ->
                        dto.toDomain()
                    }
                }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            ex.printStackTrace()
            IoResponse.Error(ex)
        }
    }

    // CAST ---------------------------------------------------------------
    override suspend fun getMovieCast(movieId: Int): IoResponse<CastAndCrew> {
        return try {
            IoResponse.Success(traktApi.getAllMovieCast(movieId).toDomain())
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            ex.printStackTrace()
            IoResponse.Error(ex)
        }
    }


    // TODO: new 31 ott
    override suspend fun getMovieProviders(movieId: Int): IoResponse<List<Provider>> {
        return try {
            val dto = tmdbApi.getMovieProviders(movieId)
            IoResponse.Success(getProvidersListOfCurrentCountry(dto))
        } catch (ex: CancellationException) {
            // CancellationException - è l’eccezione usata da Kotlin per cancellare una coroutine.
            throw ex // rilancio eccezione -> cancella la coroutines; se non la gestissi separatamente, rompo il meccanismo
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }
    }


    override suspend fun getMovieAllCountriesProviders(
        movieId: Int
    ): IoResponse<Map<String, List<Provider>>> {
        return try {
            val dto = tmdbApi.getMovieProviders(movieId)
            IoResponse.Success(getProvidersListAllCountries(dto))
        } catch (ex: CancellationException) {
            // CancellationException - è l’eccezione usata da Kotlin per cancellare una coroutine.
            throw ex // rilancio eccezione -> cancella la coroutines; se non la gestissi separatamente, rompo il meccanismo
        } catch (ex: Throwable) {
            IoResponse.Error(ex)
        }

    }


    //  TODO:GET ALL PROVIDERS GROUP BY COUNTRIES - OK
    private fun getProvidersListAllCountries(responseDto: MovieShowProvidersResponseDto): Map<String, List<Provider>> {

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


    private fun getProvidersListOfCurrentCountry(
        responseDto: MovieShowProvidersResponseDto
    ): List<Provider> {

        val countryNameDeviceDefault =
            Locale.Builder()
                .setRegion(Locale.getDefault().country)
                .build()
                .displayCountry

        return getProvidersListAllCountries(responseDto)[countryNameDeviceDefault] ?: emptyList()

    }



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
// provvisoria
object DomainProviderTypes {
    var STREAM = "Streaming"
    var BUY = "Buy"
    var RENT = "Rent"
    var ADS = "With ads"
    var FREE = "Free"
}

/*
            "buy"  - Buy
            "flatrate" - Streaming
            "rent" - Rent
            "free" - Free
            "ads" - Advertising
 */


